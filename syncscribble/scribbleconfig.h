#pragma once

#include "basics.h"
#include <string.h>
#include <map>
#include <list>
#include <string>
#include <vector>
#include "pugixml.hpp"
#include "scribblepen.h"

struct ltstr { bool operator()(const char* s1, const char* s2) const { return strcmp(s1, s2) < 0; } };

// a named set of paper, ruling line, and pen colors
struct ColorScheme {
  std::string name;
  Color paper;
  Color rule;
  std::vector<Color> pens;
};

class ScribbleConfig {
  friend class ScribbleTest;
private:
  // bools and ints
  std::map<const char*, int, ltstr> cfg;
  typedef std::map<const char*, int, ltstr>::const_iterator cfgIterator;
  // floats
  std::map<const char*, float, ltstr> cfgF;
  typedef std::map<const char*, float, ltstr>::const_iterator cfgFIterator;
  // strings
  std::map<const char*, std::string, ltstr> cfgS;
  typedef std::map<const char*, std::string, ltstr>::const_iterator cfgSIterator;

  ScribbleConfig* upconfig;

  // <scheme> entries of the config file, kept as written
  struct SchemeDef { std::string name, paper, rule, pens; };
  std::vector<SchemeDef> schemeDefs;

public:
  ScribbleConfig();
  ScribbleConfig(ScribbleConfig* _upconfig) : upconfig(_upconfig) {}
  void init();
  ScribbleConfig* getUpConfig() { return upconfig != NULL ? upconfig : this; }
  bool loadConfig(const pugi::xml_node &cfgroot);
  void saveConfig(pugi::xml_node cfgroot, bool skipdefaults = false);
  bool loadConfigString(const char* cfgstr);
  bool loadConfigFile(const char* cfgfile);
  bool saveConfigFile(const char* cfgfile, bool skipdefaults = false);
  bool setConfigValue(const char* name, const char* val);
  // settings file for copying to another device; secrets and device-specific state are left out
  bool exportFile(const char* path);
  // apply the settings listed in a settings file, leaving the rest alone; returns 0 if it isn't one, else
  //  IMPORTED plus flags for what it changed
  enum ImportFlags { IMPORTED = 1, IMPORTED_PENS = 2, IMPORTED_PALETTE = 4, IMPORTED_PAGE_COLORS = 8 };
  int importFile(const char* path);
  // the <scheme> entries of the config file
  std::vector<ColorScheme> colorSchemes() const;

  // named copies of settings files kept in dir, so that they can be applied again later
  struct SavedSettings { std::string name, path; };
  static std::vector<SavedSettings> savedSettings(const std::string& dir);
  // name to suggest for a settings file, or "" if it isn't one
  static std::string settingsName(const std::string& path);
  // replaces any saved settings with the same name
  static bool addSavedSettings(const std::string& dir, const std::string& srcpath, const std::string& name);

  ScribblePen* getPen(int num);
  void savePen(const ScribblePen& pen, int slot=-1);

  const char* isInt(const char* s) const;
  const char* isFloat(const char* s) const;
  const char* isString(const char* s) const;
  bool Bool(const char*, bool defaultval = false) const;
  int Int(const char*, int defaultval = 0) const;
  float Float(const char*, float defaultval = 0.0f) const;
  const char* String(const char* s, const char *defaultval = NULL) const;
  void set(const char* s, bool x);
  void set(const char* s, int x);
  void set(const char* s, unsigned int x) { set(s, int(x)); }
  void set(const char* s, float x);
  void set(const char* s, double x);
  void set(const char* s, const char* x);
  int removeInt(const char* s);
  int removeFloat(const char* s);
  int removeString(const char* s);

  // pens
  std::list<ScribblePen> pens;
  typedef std::list<ScribblePen>::iterator penIterator;
};
