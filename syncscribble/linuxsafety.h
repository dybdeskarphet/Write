#pragma once

#include <functional>

// onQuit is run on a separate thread on SIGTERM, SIGINT or SIGHUP, so it should only post an event to the app
//  thread; onLost is run on the thread which noticed that the connection to the X server is gone
void installLinuxSafety(std::function<void()> onQuit, std::function<void()> onLost);
