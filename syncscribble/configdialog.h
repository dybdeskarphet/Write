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
