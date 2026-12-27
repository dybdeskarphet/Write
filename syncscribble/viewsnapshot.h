#ifndef VIEWSNAPSHOT_H
#define VIEWSNAPSHOT_H

#include <functional>
#include "usvg/painter.h"

struct NVGLUframebuffer;

// A copy on the GPU of a view's content, drawn at an offset (or scaled) while the view is panned or zoomed, so
//  that not every stroke has to be redrawn for every frame.  Only usable w/ the GL renderer.
class ViewSnapshot
{
public:
  ~ViewSnapshot();
  // draw content w/ drawfn into the snapshot; tf maps screen coords to window pixels.  Must not be called
  //  during a frame
  bool render(const Transform2D& tf, const Rect& screenrect, const std::function<void(Painter*)>& drawfn);
  // draw the snapshot into dest (in the painter's coords)
  void draw(Painter* painter, const Rect& dest) const;
  // area covered, in screen coords at the time of render(); at least screenrect
  Rect coveredRect() const { return covered; }

private:
  NVGLUframebuffer* fb = NULL;
  int width = 0;
  int height = 0;
  Rect covered;
};

#endif
