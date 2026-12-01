package com.x.rat;

import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Surface;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;

public class CameraHelper {

    public interface Callback {
        void onPhoto(File f);
        void onError(String err);
    }

    public static void capture(final Context ctx, final boolean front, final Callback cb) {
        final HandlerThread ht = new HandlerThread("cam");
        ht.start();
        final Handler h = new Handler(ht.getLooper());

        try {
            final CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) { cb.onError("no camera manager"); return; }

            String target = null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics ch = cm.getCameraCharacteristics(id);
                Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
                if (facing == null) continue;
                if (front && facing == CameraCharacteristics.LENS_FACING_FRONT) target = id;
                if (!front && facing == CameraCharacteristics.LENS_FACING_BACK) target = id;
            }
            if (target == null) {
                String[] ids = cm.getCameraIdList();
                if (ids.length > 0) target = ids[0];
            }
            if (target == null) { cb.onError("no camera"); return; }

            final CameraCharacteristics ch = cm.getCameraCharacteristics(target);
            StreamConfigurationMap map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            android.util.Size[] sizes = null;
            if (map != null) {
                sizes = map.getOutputSizes(ImageFormat.JPEG);
            }
            
            android.util.Size picked = null;
            if (sizes != null) {
                for (android.util.Size s : sizes) {
                    if (picked == null) picked = s;
                    if (s.getWidth() >= 640 && s.getWidth() <= 1280) { picked = s; break; }
                }
            }
            if (picked == null) picked = new android.util.Size(640, 480);

            final ImageReader reader = ImageReader.newInstance(
                picked.getWidth(), picked.getHeight(), ImageFormat.JPEG, 1);

            final SurfaceTexture st = new SurfaceTexture(0);
            final Surface preview = new Surface(st);

            // FIX: use getCacheDir() to bypass scoped storage
            final File out = new File(ctx.getCacheDir(),
                "cam_" + System.currentTimeMillis() + ".jpg");

            final String camId = target;

            reader.setOnImageAvailableListener(r -> {
                Image img = null;
                try {
                    img = r.acquireNextImage();
                    ByteBuffer buf = img.getPlanes()[0].getBuffer();
                    byte[] bytes = new byte[buf.remaining()];
                    buf.get(bytes);
                    FileOutputStream fos = new FileOutputStream(out);
                    fos.write(bytes);
                    fos.close();
                    cb.onPhoto(out);
                } catch (Exception e) {
                    cb.onError("read: " + e.getMessage());
                } finally {
                    if (img != null) img.close();
                    try { r.close(); } catch (Exception ignored) {}
                    try { preview.release(); } catch (Exception ignored) {}
                    ht.quitSafely();
                }
            }, h);

            cm.openCamera(camId, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice dev) {
                    try {
                        CaptureRequest.Builder req = dev.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
                        req.addTarget(reader.getSurface());
                        req.set(CaptureRequest.CONTROL_MODE, CameraCharacteristics.CONTROL_MODE_AUTO);
                        req.set(CaptureRequest.JPEG_ORIENTATION, 90);

                        dev.createCaptureSession(
                            Arrays.asList(reader.getSurface(), preview),
                            new CameraCaptureSession.StateCallback() {
                                @Override public void onConfigured(CameraCaptureSession s) {
                                    try {
                                        s.capture(req.build(), null, h);
                                    } catch (Exception e) {
                                        cb.onError("cap: " + e.getMessage());
                                        dev.close();
                                    }
                                }
                                @Override public void onConfigureFailed(CameraCaptureSession s) {
                                    cb.onError("session fail");
                                    dev.close();
                                }
                            }, h);
                    } catch (Exception e) {
                        cb.onError("open: " + e.getMessage());
                        dev.close();
                    }
                }
                @Override public void onDisconnected(CameraDevice dev) { dev.close(); }
                @Override public void onError(CameraDevice dev, int e) {
                    cb.onError("cam err " + e);
                    dev.close();
                }
            }, h);

        } catch (Exception e) {
            cb.onError("init: " + e.getMessage());
            ht.quitSafely();
        }
    }
                                }
