#!/bin/sh
set -e
SCRIPTPATH="$( cd "$(dirname "$0")" >/dev/null 2>&1 ; pwd -P )"

missing=$(ldd "$SCRIPTPATH/Write" 2>/dev/null | grep "not found" || true)
if [ -n "$missing" ]; then
  echo "ERROR: Write needs these libraries, which are not installed:"
  echo "$missing"
  echo "Install your distribution's X11 (libX11, libXi, libXext, libXcursor, libXrandr) and OpenGL (libglvnd)"
  echo " packages, then run this script again."
  exit 1
fi

if ! command -v desktop-file-edit >/dev/null 2>&1 ; then
  printf '\nIf you would like to create a desktop entry for Write, please install the desktop-file-utils package and run this script again\n'
else
  DESKTOPFILE="$SCRIPTPATH/Write.desktop"
  # quotes are needed in Exec if the path contains spaces
  desktop-file-edit --set-key=Exec --set-value="\"$SCRIPTPATH/Write\" %f" "$DESKTOPFILE"
  desktop-file-edit --set-key=Icon --set-value="$SCRIPTPATH/Write144x144.png" "$DESKTOPFILE"
  #sudo desktop-file-install "$DESKTOPFILE"  # to install for all users
  desktop-file-install --dir="$HOME/.local/share/applications" "$DESKTOPFILE"
  printf '\nCreated desktop entry for Write\n'
fi

echo "*** Setup succeeded ***"
