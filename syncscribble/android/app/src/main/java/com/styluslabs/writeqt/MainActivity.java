package com.styluslabs.writeqt;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.view.KeyEvent;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.widget.Toast;
import android.util.Log;
import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.content.FileProvider;
import android.content.ClipboardManager;
import android.content.ClipDescription;
import android.database.Cursor;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.provider.OpenableColumns;
import android.system.Os;
import android.provider.Settings;

// common Android platform layer (ugui/platforms/android/)
public class MainActivity extends com.styluslabs.ugui.MainActivity
{
  static {
    // must load C++ runtime explicitly on API < 23
    try { System.loadLibrary("c++_shared"); } catch(UnsatisfiedLinkError e) {}
    System.loadLibrary("main");
  }

  // see androidhelper.cpp
  private static native void jniInsertImage(Bitmap bitmap, String mimetype, boolean fromintent);
  private static native void jniOpenFile(String filename);
  private static native void jniOpenFileDesc(String filename, int fd);
  private static native int  jniNotify(int code);

  // multiplex simple actions into a single method (jniNotify) to make adding new ones easier
  // these must match the values in androidhelper.h
  private static final int A_CLICK_SOUND = 1000;
  private static final int A_KEEP_SCREEN_ON = 1001;
  private static final int A_REQ_PERM = 1002;
  private static final int A_REQ_PERM_FAIL = 1003;
  private static final int A_VOL_KEYS = 1004;
  private static final int A_GPU_BLACKLIST = 1005;
  private static final int A_CLIPBOARD_SERIAL = 1006;
  private static final int A_CHECK_PERM = 1007;
  private static final int A_SYSTEM_DARK_MODE = 1008;
  private static final int A_UI_CHANGED = 1009;

  private ClipboardManager mClipboardMgr = null;

  @Override
  protected void onNewIntent(Intent intent)
  {
    String action = intent.getAction();
    if(Intent.ACTION_SEND.equals(action)) {
      if(intent.getType() != null && intent.getType().startsWith("image/")) {
        final Uri imageURI = (Uri)intent.getParcelableExtra(Intent.EXTRA_STREAM);
        if(doInsertImage(new ImageInputStreamFactory() {
            public InputStream getStream() throws FileNotFoundException {
              return getContentResolver().openInputStream(imageURI);
            }
          }, true)) {
          Toast.makeText(this, "Image copied to clipboard. Paste where desired.", Toast.LENGTH_SHORT).show();
        }
      }
    }
    else if(Intent.ACTION_VIEW.equals(action) || Intent.ACTION_EDIT.equals(action)) {
      if(("text/html".equals(intent.getType()) || "image/svg+xml".equals(intent.getType()))
          && intent.getData() != null) {
        if(intent.getData().toString().startsWith("content://")) {
          try {
            // openFileDescriptor only works for mode="r", but /proc/self/fd/<fd> gives us symlink to actual
            //  file which we can open for writing
            ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(intent.getData(), "r");
            if(isUsableFile(pfd))
              jniOpenFileDesc(intent.getData().getPath(), pfd.getFd());
            else
              openCopy(intent.getData(), intent.getType());
            pfd.close();
          } catch(Exception e) {
            Log.v("onNewIntent", "Error opening document: " + intent.getData().toString(), e);
          }
        }
        else
          jniOpenFile(intent.getData().getPath());
      }
    }
    else
      super.onNewIntent(intent);
  }

  // can the file behind pfd be opened by path?  Not for pipes and other apps' private files
  private boolean isUsableFile(ParcelFileDescriptor pfd)
  {
    try {
      String path = Os.readlink("/proc/self/fd/" + pfd.getFd());
      // for shared storage, keep opening the original: native code asks for storage permission if necessary
      if(path.startsWith("/storage/") || path.startsWith("/sdcard/"))
        return true;
      new FileInputStream(path).close();
      return true;
    } catch(Exception e) {
      return false;
    }
  }

  // name supplied by the provider is untrusted: use only the final component, and never overwrite a file
  private File importFile(Uri uri, String mimetype)
  {
    String name = null;
    try(Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
      if(c != null && c.moveToFirst())
        name = c.getString(0);
    } catch(Exception e) {}
    name = name == null ? "" : new File(name).getName();
    String ext = "text/html".equals(mimetype) ? ".html" : ".svg";
    int dot = name.lastIndexOf('.');
    if(dot > 0) {
      ext = name.substring(dot);
      name = name.substring(0, dot);
    }
    if(name.isEmpty() || name.startsWith("."))
      name = "document";
    File dir = new File(getExternalFilesDir(null), "Imported");
    dir.mkdirs();
    File file = new File(dir, name + ext);
    for(int ii = 2; file.exists(); ++ii)
      file = new File(dir, name + " (" + ii + ")" + ext);
    return file;
  }

  private void openCopy(final Uri uri, final String mimetype)
  {
    // copy on a separate thread since provider may have to download the file
    new Thread(new Runnable() { @Override public void run() {
      final File file = importFile(uri, mimetype);
      try(InputStream in = getContentResolver().openInputStream(uri);
          FileOutputStream out = new FileOutputStream(file)) {
        byte[] buf = new byte[65536];
        int len;
        while((len = in.read(buf)) > 0)
          out.write(buf, 0, len);
      }
      catch(Exception e) {
        Log.v("openCopy", "Error copying document: " + uri.toString(), e);
        file.delete();
        showToast("Error opening document");
        return;
      }
      jniOpenFile(file.getAbsolutePath());
      showToast("Opened a copy: changes won't be saved to the original");
    }}).start();
  }

  private void showToast(final String msg)
  {
    runOnUiThread(new Runnable() { @Override public void run() {
      Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
    }});
  }

  // setPrimaryClip() fails for very large clips
  @Override
  public void setClipboard(String text)
  {
    try {
      super.setClipboard(text);
    } catch(RuntimeException e) {
      Log.v("setClipboard", "Error setting clipboard", e);
      showToast("Selection too large to copy to other apps");
    }
  }

  // roots of removable storage volumes (e.g. SD cards), one per line
  public String removableStorage()
  {
    StringBuilder res = new StringBuilder();
    for(File dir : getExternalFilesDirs(null)) {
      if(dir == null || !Environment.isExternalStorageRemovable(dir))
        continue;
      String path = dir.getAbsolutePath();
      int end = path.indexOf("/Android/data/");
      if(end > 0)
        res.append(path, 0, end).append('\n');
    }
    return res.toString();
  }

  // dark mode changes don't restart the activity (see configChanges in manifest), so tell the app
  @Override
  public void onConfigurationChanged(Configuration newConfig)
  {
    super.onConfigurationChanged(newConfig);
    jniNotify(A_UI_CHANGED);
  }

  // system colors may have changed while we were in the background
  @Override
  protected void onResume()
  {
    super.onResume();
    jniNotify(A_UI_CHANGED);
  }

  // Material You: CSS overriding the colors in ugui/theme.cpp w/ the system (wallpaper) palette
  public String systemColorsCSS()
  {
    if(android.os.Build.VERSION.SDK_INT < 31)
      return "";
    return "svg.window {"
        + color("dark", android.R.color.system_neutral1_900)
        + color("window", android.R.color.system_neutral1_800)
        + color("light", android.R.color.system_neutral2_700)
        + color("base", android.R.color.system_neutral1_900)
        + color("button", android.R.color.system_neutral2_700)
        + color("hovered", android.R.color.system_accent1_700)
        + color("pressed", android.R.color.system_accent1_700)
        + color("checked", android.R.color.system_accent1_700)
        + color("title", android.R.color.system_accent1_200)
        + color("text", android.R.color.system_neutral1_50)
        + color("text-weak", android.R.color.system_neutral2_300)
        + color("text-bg", android.R.color.system_neutral1_900)
        + color("icon", android.R.color.system_neutral2_100)
        + color("icon-disabled", android.R.color.system_neutral2_500)
        + "}\nsvg.window.light {"
        + color("dark", android.R.color.system_neutral1_50)
        + color("window", android.R.color.system_neutral1_100)
        + color("light", android.R.color.system_neutral2_200)
        + color("base", android.R.color.system_neutral1_10)
        + color("button", android.R.color.system_neutral2_200)
        + color("hovered", android.R.color.system_accent1_100)
        + color("pressed", android.R.color.system_accent1_100)
        + color("checked", android.R.color.system_accent1_200)
        + color("title", android.R.color.system_accent1_600)
        + color("text", android.R.color.system_neutral1_900)
        + color("text-weak", android.R.color.system_neutral2_600)
        + color("text-bg", android.R.color.system_neutral1_50)
        + color("icon", android.R.color.system_neutral2_800)
        + color("icon-disabled", android.R.color.system_neutral2_400)
        // highlights which theme.cpp doesn't get from a variable, e.g. the active tool
        + "}\n.toolbutton.checked .checkmark { fill: " + hex(android.R.color.system_accent1_400) + "; }"
        + "\n.toolbutton.checked.once .checkmark { fill: " + hex(android.R.color.system_accent1_600) + "; }"
        + "\n.checkmark { color: " + hex(android.R.color.system_accent1_400) + "; }\n";
  }

  private String hex(int colorid)
  {
    return String.format("#%06X", getColor(colorid) & 0xFFFFFF);
  }

  private String color(String name, int colorid)
  {
    return " --" + name + ": " + hex(colorid) + ";";
  }

  @Override
  protected boolean wantKey(int keyCode)
  {
    if(keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)
      return jniNotify(A_VOL_KEYS) != 0;
    return super.wantKey(keyCode);
  }

  private String packageId()
  {
    return getApplicationContext().getPackageName();  //BuildConfig.APPLICATION_ID
  }

  // called from app thread
  public int doAction(int actionid)
  {
    if(actionid == A_CLICK_SOUND) {
      AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
      am.playSoundEffect(AudioManager.FX_KEY_CLICK);
    }
    else if(actionid == A_KEEP_SCREEN_ON) {
      keepScreenOn(true);
    }
    else if(actionid == A_REQ_PERM) {
      runOnUiThread(new Runnable() { @Override public void run() { requestStoragePermission(); } });
    }
    else if(actionid == A_GPU_BLACKLIST) {
      String model = android.os.Build.MODEL;
      // blacklist Galaxy Tab A, Mediapad M5 lite
      return model.startsWith("SM-T5") || model.startsWith("SM-P5") || model.startsWith("BAH2") ? 1 : 0;
    }
    else if(actionid == A_CLIPBOARD_SERIAL) {
      if(mClipboardMgr == null)
        mClipboardMgr = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
      if(mClipboardMgr != null) {
        ClipDescription desc = mClipboardMgr.getPrimaryClipDescription();
        if(desc != null && android.os.Build.VERSION.SDK_INT >= 26)
          return (int) (desc.getTimestamp() & Integer.MAX_VALUE);
      }
      return -1;
    }
    else if(actionid == A_SYSTEM_DARK_MODE) {
      int night = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
      return night == Configuration.UI_MODE_NIGHT_YES ? 1 : 0;
    }
    else if(actionid == A_CHECK_PERM) {
      int res = 0;  // 0x1 - WRITE_EXTERNAL_STORAGE, 0x2 - API level >= 30, 0x4 - MANAGE_EXTERNAL_STORAGE
      if(android.os.Build.VERSION.SDK_INT >= 30)
        res += Environment.isExternalStorageManager() ? 6 : 2;
      else if(android.os.Build.VERSION.SDK_INT >= 23)
        res += checkSelfPermission(
            Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED ? 1 : 0;
      return res;
    }
    return 0;
  }

  private void requestStoragePermission()
  {
    if(android.os.Build.VERSION.SDK_INT >= 30) {
      Uri uri = Uri.parse("package:" + packageId());
      Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, uri);
      startActivity(intent);
      // must restart app for MANAGE_EXTERNAL_STORAGE permission to take effect
      System.exit(0);  //finishAffinity(); -- got messed up graphics in same cases
    }
    else if(android.os.Build.VERSION.SDK_INT >= 23) {
      requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, A_REQ_PERM);
    }
  }

  @Override
  public void onRequestPermissionsResult(int requestCode, String permissions[], int[] grantResults)
  {
    if(requestCode == A_REQ_PERM) {
      if(grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED)
        jniNotify(A_REQ_PERM);
      else
        jniNotify(A_REQ_PERM_FAIL);
    }
    else
      super.onRequestPermissionsResult(requestCode, permissions, grantResults);
  }

  // called from app thread at end of ScribbleApp::init()
  public void processInitialIntent()
  {
    runOnUiThread(new Runnable() { @Override public void run() {
      // don't replay the original intent if task is reopened from Recents after process was killed
      if((getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0)
        onNewIntent(getIntent());
    } });
  }

  public void sendDocument(String filepath, String mimetype, String title)
  {
    final String finaltitle = title;
    String authority = packageId() + ".fileprovider";
    File file = new File(filepath);
    Uri contentUri = FileProvider.getUriForFile(this, authority, file);
    final Intent intent = new Intent(android.content.Intent.ACTION_SEND);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    intent.putExtra(Intent.EXTRA_SUBJECT, title);
    intent.putExtra(Intent.EXTRA_STREAM, contentUri);
    intent.setType(mimetype);
    startActivity(Intent.createChooser(intent, finaltitle));
  }

  // loading raw resources from APK
  public boolean assetToFile(String resname, String outfile)
  {
    try {
      File file = new File(outfile);
      // ensure that path exists
      if(!file.exists())
        file.getParentFile().mkdirs();
      FileOutputStream out = new FileOutputStream(file);
      InputStream in = getAssets().open(resname);
      byte[] buf = new byte[65536];
      int len;
      while((len = in.read(buf)) > 0)
        out.write(buf, 0, len);
      in.close();
      out.close();
      return true;
    }
    catch(IOException e) {
      return false;
    }
  }

  // image insertion

  private static final int ID_GETIMG = 1022;

  private interface ImageInputStreamFactory {
    InputStream getStream() throws FileNotFoundException;
  }

  // ref: http://stackoverflow.com/questions/4455558/allow-user-to-select-camera-or-gallery-for-image
  public void combinedGetImage()
  {
    final File cameraFile = new File(getExternalCacheDir(), "_camera.jpg");
    cameraFile.delete();  // remove existing
    String authority = packageId() + ".fileprovider";
    Uri outputFileUri = FileProvider.getUriForFile(this, authority, cameraFile);
    // capture image (camera) intents - get all and add to list
    final java.util.List<Intent> cameraIntents = new java.util.ArrayList<Intent>();
    final Intent captureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
    final java.util.List<ResolveInfo> listCam = getPackageManager().queryIntentActivities(captureIntent, 0);
    for(ResolveInfo res : listCam) {
      final Intent intent = new Intent(captureIntent);
      intent.setComponent(new android.content.ComponentName(res.activityInfo.packageName, res.activityInfo.name));
      intent.setPackage(res.activityInfo.packageName);
      intent.putExtra(MediaStore.EXTRA_OUTPUT, outputFileUri);
      cameraIntents.add(intent);
    }

    // select image intents
    final Intent galleryIntent = new Intent();
    galleryIntent.setType("image/*");
    galleryIntent.setAction(Intent.ACTION_PICK);  // ACTION_GET_CONTENT shows generic file chooser

    // combined intent
    final Intent chooserIntent = Intent.createChooser(galleryIntent, "Select Image");
    // prepend the camera options
    chooserIntent.putExtra(Intent.EXTRA_INITIAL_INTENTS, cameraIntents.toArray(new android.os.Parcelable[]{}));
    startActivityForResult(chooserIntent, ID_GETIMG);
  }

  private boolean doInsertImage(ImageInputStreamFactory streamfactory, boolean fromintent)
  {
    BitmapFactory.Options opt = new BitmapFactory.Options();
    opt.inPreferredConfig = Bitmap.Config.ARGB_8888;
    opt.inSampleSize = 1;
    Bitmap img = null;
    do {
      try {
        img = BitmapFactory.decodeStream(streamfactory.getStream(), null, opt);
      }
      catch(OutOfMemoryError e) {}
      catch(Exception e) {
        Log.v("doInsertImage", "Exception decoding image: ", e);
        break;
      }
      opt.inSampleSize *= 2;
    } while(img == null && opt.inSampleSize <= 16);
    if(img != null && img.getWidth() > 0 && img.getHeight() > 0)
      jniInsertImage(applyOrientation(img, streamfactory), opt.outMimeType, fromintent);
    else {
      Toast.makeText(this, "Error opening image", Toast.LENGTH_SHORT).show();
      return false;
    }
    return true;
  }

  // cameras often store photos sideways, w/ the orientation in EXIF data, which BitmapFactory ignores
  private Bitmap applyOrientation(Bitmap img, ImageInputStreamFactory streamfactory)
  {
    if(android.os.Build.VERSION.SDK_INT < 24)
      return img;  // ExifInterface can't read from a stream
    try(InputStream in = streamfactory.getStream()) {
      Matrix m = new Matrix();
      switch(new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: m.setScale(-1, 1); break;
        case ExifInterface.ORIENTATION_ROTATE_180: m.setRotate(180); break;
        case ExifInterface.ORIENTATION_FLIP_VERTICAL: m.setScale(1, -1); break;
        case ExifInterface.ORIENTATION_TRANSPOSE: m.setRotate(90); m.postScale(-1, 1); break;
        case ExifInterface.ORIENTATION_ROTATE_90: m.setRotate(90); break;
        case ExifInterface.ORIENTATION_TRANSVERSE: m.setRotate(270); m.postScale(-1, 1); break;
        case ExifInterface.ORIENTATION_ROTATE_270: m.setRotate(270); break;
        default: return img;
      }
      return Bitmap.createBitmap(img, 0, 0, img.getWidth(), img.getHeight(), m, true);
    }
    catch(Exception | OutOfMemoryError e) {
      Log.v("applyOrientation", "Error rotating image: ", e);
      return img;
    }
  }

  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent intent)
  {
    if(requestCode == ID_GETIMG && resultCode == RESULT_OK) {
      // MediaStore.ACTION_IMAGE_CAPTURE.equals(intent.getAction() no longer seems to work
      final File cameraFile = new File(getExternalCacheDir(), "_camera.jpg");
      if(cameraFile.length() > 0) {
        doInsertImage(new ImageInputStreamFactory() {
          public InputStream getStream() throws FileNotFoundException {
            return new FileInputStream(cameraFile);
          }
        }, false);
      }
      else if(intent != null && intent.getData() != null) {
        final Uri streamuri = intent.getData();
        doInsertImage(new ImageInputStreamFactory() {
          public InputStream getStream() throws FileNotFoundException {
            return getContentResolver().openInputStream(streamuri);
          }
        }, false);
      }
    }
    else
      super.onActivityResult(requestCode, resultCode, intent);
  }
}
