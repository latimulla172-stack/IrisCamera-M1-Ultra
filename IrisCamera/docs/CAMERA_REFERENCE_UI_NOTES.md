# Camera reference UI pass

The live camera screen intentionally contains no IRIS wordmark, logo, watermark, or app name. Product identity remains in Settings > About (the About destination is the app's settings surface).

The camera screen now uses a full-bleed preview, subtle four-corner framing marks, a floating translucent zoom capsule, a centered mode strip, and a centered shutter flanked by Gallery and lens-switch actions. The app-wide navigation dock and banner placement are suppressed on the camera destination so they do not cover the viewfinder or capture controls. Settings remains accessible through a small top utility control.

Only modes backed by the current engine are shown: Photo, Video, Pro (when manual sensor controls are supported), and Slow Motion (when high-speed capture is supported). Cinematic, Portrait, and Panorama are intentionally not presented as functional modes until their capture pipelines exist.

The Gallery shortcut currently opens the Gallery destination; it is not yet a live thumbnail of the last captured image. A device build and screenshot comparison are still required to tune exact spacing across screen sizes and camera cutouts.
