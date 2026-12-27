// Linux: don't lose unsaved work when the process is asked to end or the X server reports an error
// - kept apart from the rest of the app because of the macros defined by Xlib.h

#include <X11/Xlib.h>
#include <signal.h>
#include <stdio.h>
#include <unistd.h>
#include <functional>
#include <initializer_list>
#include <thread>

#include "linuxsafety.h"

static int quitPipe[2] = {-1, -1};
static std::function<void()> connectionLost;

// only async-signal-safe calls are allowed here
static void onQuitSignal(int)
{
  const char c = 0;
  if(write(quitPipe[1], &c, 1) != 1) {}
}

// Xlib's default handler exits the process, e.g. if a window involved in a clipboard transfer or drag is gone
static int onXError(Display* dpy, XErrorEvent* e)
{
  char msg[256] = "";
  XGetErrorText(dpy, e->error_code, msg, sizeof(msg));
  fprintf(stderr, "X error (ignored): %s (request %d.%d)\n", msg, int(e->request_code), int(e->minor_code));
  return 0;
}

// Xlib exits when this returns, so save now
static int onXIOError(Display*)
{
  static bool handled = false;  // saving could try to use the display again
  if(!handled && connectionLost) {
    handled = true;
    connectionLost();
  }
  return 0;
}

void installLinuxSafety(std::function<void()> onQuit, std::function<void()> onLost)
{
  connectionLost = onLost;
  XSetErrorHandler(onXError);
  XSetIOErrorHandler(onXIOError);

  if(quitPipe[0] >= 0 || pipe(quitPipe) != 0)
    return;
  std::thread([onQuit](){
    char c;
    while(read(quitPipe[0], &c, 1) == 1)
      onQuit();
  }).detach();
  // SA_RESETHAND: a second signal ends the process even if we are stuck
  struct sigaction act = {};
  act.sa_handler = onQuitSignal;
  act.sa_flags = SA_RESETHAND | SA_RESTART;
  sigemptyset(&act.sa_mask);
  for(int sig : {SIGTERM, SIGINT, SIGHUP})
    sigaction(sig, &act, NULL);
}
