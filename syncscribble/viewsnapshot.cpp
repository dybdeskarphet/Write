#include "viewsnapshot.h"
#include <cmath>
#include "application.h"
#include "nanovg_gl_utils.h"

ViewSnapshot::~ViewSnapshot()
{
  // the framebuffer's image belongs to the painter, which is deleted at shutdown
  if(fb && Application::painter)
    nvgluDeleteFramebuffer(fb);
}

bool ViewSnapshot::render(
    const Transform2D& tf, const Rect& screenrect, const std::function<void(Painter*)>& drawfn)
{
  Painter* painter = Application::painter;
  if(!painter || !Application::glRender)
    return false;
  // cover whole window pixels, so that content is drawn w/ the same subpixel alignment as in the window
  Rect px = tf.mapRect(screenrect);
  px = Rect::ltrb(std::floor(px.left), std::floor(px.top), std::ceil(px.right), std::ceil(px.bottom));
  const int w = int(px.width()), h = int(px.height());
  if(w <= 0 || h <= 0)
    return false;
  if(!fb || w != width || h != height) {
    if(fb)
      nvgluDeleteFramebuffer(fb);
    fb = nvgluCreateFramebuffer(painter->vg, w, h, Application::glFramebufferFlags());
    width = w;
    height = h;
    if(!fb)
      return false;
  }
  covered = tf.inverse().mapRect(px);

  const Rect prevDeviceRect = painter->deviceRect;
  const int prevFBO = nvgluBindFramebuffer(fb);
  painter->deviceRect = Rect::wh(w, h);
  painter->beginFrame();
  painter->translate(-px.left, -px.top);
  painter->transform(tf);
  painter->setsRGBAdjAlpha(false);  // as for drawing to window
  drawfn(painter);
  nvgluSetScissor(0, 0, 0, 0);  // may be left set by last window frame
  nvgluClear(nvgRGBA(0, 0, 0, 255));
  painter->endFrame();
  nvgluBindFBO(prevFBO);
  painter->deviceRect = prevDeviceRect;
  return true;
}

void ViewSnapshot::draw(Painter* painter, const Rect& dest) const
{
  if(!fb)
    return;
  NVGcontext* vg = painter->vg;
  painter->save();
  painter->setAntiAlias(false);
  NVGpaint paint = nvgImagePattern(
      vg, dest.left, dest.top, dest.width(), dest.height(), 0, nvgluGetImageHandle(fb), 1.0f);
  nvgBeginPath(vg);
  nvgRect(vg, dest.left, dest.top, dest.width(), dest.height());
  nvgFillPaint(vg, paint);
  nvgFill(vg);
  painter->restore();
}
