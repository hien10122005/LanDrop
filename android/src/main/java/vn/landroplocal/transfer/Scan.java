package vn.landroplocal.transfer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Scan extends Activity implements SurfaceHolder.Callback {
    Camera camera;
    SurfaceHolder holder;
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    volatile boolean scanning, active;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout panel = new FrameLayout(this);
        SurfaceView preview = new SurfaceView(this);
        preview.setOnClickListener(v -> {
            if (camera != null && active) {
                try { camera.autoFocus((ok, c) -> {}); } catch (Exception ignored) {}
            }
        });
        panel.addView(preview);
        float dp = getResources().getDisplayMetrics().density;

        View box = new View(this);
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(Color.TRANSPARENT);
        frame.setStroke((int) (3 * dp), 0xff7ad6b1);
        frame.setCornerRadius(16 * dp);
        box.setBackground(frame);
        int side = (int) (240 * dp);
        panel.addView(box, new FrameLayout.LayoutParams(side, side, Gravity.CENTER));

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = (int) (16 * dp);
        bottomBar.setPadding(pad, pad, pad, pad);

        TextView hint = new TextView(this);
        hint.setText("Đưa mã QR trên PC hoặc điện thoại nhận vào khung (chạm màn hình để lấy nét)");
        hint.setTextColor(Color.WHITE);
        hint.setBackgroundColor(0xB30E1512);
        hint.setPadding((int) (14 * dp), (int) (8 * dp), (int) (14 * dp), (int) (8 * dp));
        hint.setGravity(Gravity.CENTER);
        bottomBar.addView(hint);

        Button cancel = new Button(this);
        cancel.setText("Đóng camera");
        cancel.setContentDescription("Đóng trình quét mã QR");
        cancel.setAllCaps(false);
        cancel.setTextColor(Color.WHITE);
        cancel.setBackgroundColor(0xE61B4D3E);
        cancel.setMinimumHeight((int) (48 * dp));
        cancel.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(-1, -2);
        btnLp.topMargin = (int) (10 * dp);
        bottomBar.addView(cancel, btnLp);

        if (Build.VERSION.SDK_INT >= 30) {
            bottomBar.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(pad + i.left, pad, pad + i.right, pad + i.bottom);
                return insets;
            });
        } else {
            bottomBar.setPadding(pad, pad, pad, (int) (32 * dp));
        }

        panel.addView(bottomBar, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(panel);
        preview.getHolder().addCallback(this);
    }

    public void surfaceCreated(SurfaceHolder h) { holder = h; start(); }
    public void surfaceChanged(SurfaceHolder h, int format, int w, int height) {}
    public void surfaceDestroyed(SurfaceHolder h) { holder = null; release(); }
    protected void onResume() { super.onResume(); active = true; start(); }
    protected void onPause() { active = false; release(); super.onPause(); }
    protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }

    void release() {
        if (camera != null) {
            camera.setPreviewCallback(null);
            camera.release();
            camera = null;
        }
    }

    private static String tryDecode(QRCodeReader reader, Map<DecodeHintType, Object> hints, byte[] data, int w, int h) {
        try {
            PlanarYUVLuminanceSource src = new PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false);
            return reader.decode(new BinaryBitmap(new HybridBinarizer(src)), hints).getText();
        } catch (Exception ignored) {
            return null;
        }
    }

    static String decode(byte[] yuv, int w, int h) {
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        QRCodeReader reader = new QRCodeReader();

        // 0 degrees
        String found = tryDecode(reader, hints, yuv, w, h);
        if (found != null) return found;

        // 90 degrees clockwise (typical portrait camera preview)
        byte[] rot90 = new byte[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) rot90[x * h + (h - 1 - y)] = yuv[y * w + x];
        found = tryDecode(reader, hints, rot90, h, w);
        if (found != null) return found;

        // 270 degrees (some landscape/reverse sensor mounts)
        byte[] rot270 = new byte[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) rot270[(w - 1 - x) * h + y] = yuv[y * w + x];
        return tryDecode(reader, hints, rot270, h, w);
    }

    private int displayRotationDegrees() {
        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        int deg = 0;
        if (rotation == Surface.ROTATION_90) deg = 90;
        else if (rotation == Surface.ROTATION_180) deg = 180;
        else if (rotation == Surface.ROTATION_270) deg = 270;
        Camera.CameraInfo info = new Camera.CameraInfo();
        Camera.getCameraInfo(0, info);
        return (info.orientation - deg + 360) % 360;
    }

    void start() {
        if (!active || holder == null || camera != null) return;
        try {
            camera = Camera.open();
            Camera.Parameters params = camera.getParameters();
            List<String> modes = params.getSupportedFocusModes();
            if (modes != null) {
                if (modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                    params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
                } else if (modes.contains(Camera.Parameters.FOCUS_MODE_AUTO)) {
                    params.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
                }
            }
            camera.setParameters(params);
            Camera.Size size = camera.getParameters().getPreviewSize();
            camera.setDisplayOrientation(displayRotationDegrees());
            camera.setPreviewDisplay(holder);
            camera.setPreviewCallback((bytes, c) -> {
                if (scanning || !active || bytes == null) return;
                scanning = true;
                byte[] frame = bytes.clone();
                worker.execute(() -> {
                    String value = decode(frame, size.width, size.height);
                    runOnUiThread(() -> {
                        scanning = false;
                        if (active && value != null && LanValidation.validScanLink(value)) {
                            active = false;
                            setResult(RESULT_OK, new Intent().putExtra("link", value));
                            finish();
                        }
                    });
                });
            });
            camera.startPreview();
        } catch (Exception e) {
            Toast.makeText(this, "Không mở được camera. Hãy dùng IP và PIN.", Toast.LENGTH_LONG).show();
            finish();
        }
    }
}
