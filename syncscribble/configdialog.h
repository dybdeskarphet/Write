#pragma once

#include "scribbleconfig.h"
#include "ugui/widgets.h"
#include <set>

class ConfigDialog : public Dialog
{
public:
  ConfigDialog(ScribbleConfig* _cfg);
  void accept();
  void resetPrefs();
  void toggleAdvPrefs(bool show);
  // set value by key; takes precedence over the control (if any) for that key
  bool setValue(const std::string& key, const char* val);

private:
  void init();

  ScribbleConfig* cfg = NULL;
  std::set<std::string> editedKeys;
  Widget* toolStack;
  std::vector<Widget*> allprops;
  typedef std::map<std::string, Widget*> PropGroups_t;
  PropGroups_t propGroups;
};

// settings files imported earlier: click one to apply it, or delete it
class SavedSettingsDialog : public Dialog
{
public:
  enum { IMPORT = 2 };  // result, in addition to ACCEPTED (apply `selected`) and CANCELLED
  SavedSettingsDialog(const std::string& dir);
  std::string selected;  // path of the clicked settings

private:
  Widget* createSettingsRow(const ScribbleConfig::SavedSettings& saved);

  Widget* emptyNote = NULL;
  int numRows = 0;
};

// ask what to call imported settings; returns "" if cancelled
std::string execSettingsNameDialog(const std::string& suggested,
    const std::vector<ScribbleConfig::SavedSettings>& existing);
