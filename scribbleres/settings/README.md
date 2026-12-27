# Settings files

Copy a file to your device, then in Write: menu > Saved Settings > Import. You can name it, and it stays in
the list until you delete it.

A settings file can list as little as you like; everything else is left as it is.

```xml
<map name="My notes">
  <int name="pageColor" value="#202124"/>
  <int name="ruleColor" value="#608090B0"/>
  <string name="savedColors" value="#F0F0F0,#FF7B72,#7EE787"/>
  <pen color="#F0F0F0" width="1.6"/>
</map>
```

Colors are `#RRGGBB` or `#AARRGGBB`. `<pen>` entries replace the saved pens.

To also get a "Pen Colors" menu and a "Color scheme" choice in Page Setup, add `<scheme>` entries:

```xml
<scheme name="Night" paper="#101010" rule="#404040" pens="#EEEEEE,#FF7B72"/>
```
