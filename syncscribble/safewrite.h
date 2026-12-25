#pragma once
#include "ulib/fileutil.h"

#if !PLATFORM_WIN
#include <errno.h>
#include <fcntl.h>
#include <limits.h>
#include <stdlib.h>
#include <sys/stat.h>
#include <unistd.h>
#endif

// Crash-safe rewrite of a FileStream's file: writes go to a temporary file in the same directory, which commit()
//  renames over the original, so an interrupted or failed save leaves the original as it was
// - the file is written in place (as before) for other stream types, on Windows, and if the directory doesn't
//  allow creating the temporary file
class SafeWrite
{
  FileStream* fstrm = NULL;
  IOStream* strm = NULL;
  FILE* orig = NULL;  // original file while writing to temporary file
  std::string target, tmp;

public:
  SafeWrite() {}
  SafeWrite(const SafeWrite&) = delete;
  ~SafeWrite() { rollback(); }

  bool inPlace() const { return !orig; }

  // prepare _strm for writing everything after the first keep bytes of its current contents; returns false on
  //  error, in which case nothing has been modified
  bool begin(IOStream* _strm, size_t keep = 0)
  {
    strm = _strm;
#if !PLATFORM_WIN
    if(strm->type() == IOStream::FILESTREAM && strm->is_open() && strm->name()[0]) {
      fstrm = static_cast<FileStream*>(strm);
      char buff[PATH_MAX];
      target = realpath(strm->name(), buff) ? buff : strm->name();  // replace target of symlink, not the link
      // rename() would replace a read-only file
      if(access(target.c_str(), W_OK) != 0 && errno != ENOENT)
        return false;
      size_t namepos = target.find_last_of('/') + 1;  // 0 if no '/'
      tmp = target.substr(0, namepos) + "." + target.substr(namepos) + ".saving";
      FILE* f = fopen(tmp.c_str(), "wb+");
      if(f) {
        struct stat st;
        if(fstat(fileno(fstrm->file), &st) == 0)
          fchmod(fileno(f), st.st_mode & 07777);  // fails on some Android file systems; not important
        if(!copyHead(fstrm->file, f, keep)) {
          fclose(f);
          unlink(tmp.c_str());
          return false;
        }
        orig = fstrm->file;
        fstrm->file = f;
        return true;
      }
      if(errno != EACCES && errno != EPERM && errno != EROFS && errno != ENAMETOOLONG)
        return false;  // e.g. disk full - writing in place would destroy the file
    }
#endif
    if(keep == 0 && !(strm->truncate(0) && strm->is_open()))
      return false;
    strm->clearError();
    return true;
  }

  // flush and replace the original file; returns false on error
  bool commit()
  {
    if(!strm->flush() || !strm->good())
      return false;
#if !PLATFORM_WIN
    if(orig) {
      if(fsync(fileno(fstrm->file)) != 0 || rename(tmp.c_str(), target.c_str()) != 0)
        return false;
      fclose(orig);
      orig = NULL;  // fstrm->file now refers to target
      // make the rename durable
      int dirfd = open(target.substr(0, target.find_last_of('/') + 1).c_str(), O_RDONLY);
      if(dirfd >= 0) {
        fsync(dirfd);
        close(dirfd);
      }
    }
#endif
    return true;
  }

private:
  void rollback()
  {
#if !PLATFORM_WIN
    if(orig) {
      fclose(fstrm->file);
      fstrm->file = orig;
      orig = NULL;
      unlink(tmp.c_str());
    }
#endif
  }

  static bool copyHead(FILE* src, FILE* dest, size_t len)
  {
    if(len == 0)
      return true;
    if(fseek(src, 0, SEEK_SET) != 0)
      return false;
    std::vector<char> buff(1 << 16);
    while(len > 0) {
      size_t n = std::min(len, buff.size());
      if(fread(buff.data(), 1, n, src) != n || fwrite(buff.data(), 1, n, dest) != n)
        return false;
      len -= n;
    }
    return true;
  }
};

// open a file to be saved to, without truncating an existing one (SafeWrite::begin() does that if necessary)
inline FileStream* openForSave(const char* filename)
{
  FileStream* strm = new FileStream(filename, "rb+");
  if(!strm->is_open() && !FSPath(filename).exists())
    strm->open("wb+");
  return strm;
}
