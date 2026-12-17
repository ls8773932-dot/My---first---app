package com.jarvis.puppy;

import android.Manifest;
import androidx.activity.ComponentActivity;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Size;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.MediaStoreOutputOptions;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executor;

public final class CameraActivity extends ComponentActivity {
    private static final int REQUEST_PERMISSIONS = 72;
    private PreviewView previewView;
    private ImageCapture imageCapture;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;
    private TextView recordButton, status;
    private boolean recordingNow = false;

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable bg(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke); return d;
    }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setTypeface(Typeface.create("sans-serif-" + (bold ? "medium" : "regular"), 0));
        return t;
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(Color.BLACK);
        previewView = new PreviewView(this); previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        root.addView(previewView, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout overlay = new LinearLayout(this); overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setPadding(dp(20), dp(22), dp(20), dp(20));
        FrameLayout.LayoutParams op = new FrameLayout.LayoutParams(-1, -1); root.addView(overlay, op);
        TextView top = label("J A R V I S     /     CAMERA", 15, 0xFFF4F8FF, true);
        top.setPadding(dp(14), dp(14), dp(14), dp(14)); top.setBackground(bg(0xAA071321, 0x553F91C8, 16));
        overlay.addView(top, new LinearLayout.LayoutParams(-1, -2));
        status = label("CAMERA READY", 11, 0xFFB9DFFF, true);
        LinearLayout.LayoutParams st = new LinearLayout.LayoutParams(-1, -2); st.topMargin = dp(10); overlay.addView(status, st);
        View spacer = new View(this); overlay.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1));
        LinearLayout controls = new LinearLayout(this); controls.setGravity(Gravity.CENTER); controls.setPadding(dp(12), dp(12), dp(12), dp(12));
        controls.setBackground(bg(0xDD071321, 0x554C9CD1, 22)); overlay.addView(controls, new LinearLayout.LayoutParams(-1, -2));
        TextView photo = label("PHOTO", 13, Color.WHITE, true); photo.setPadding(dp(18), dp(18), dp(18), dp(18));
        photo.setBackground(bg(0xFF17456A, 0xFF62B9F2, 50)); controls.addView(photo, new LinearLayout.LayoutParams(0, -2, 1));
        photo.setOnClickListener(v -> takePhoto());
        recordButton = label("●  RECORD", 13, Color.WHITE, true); recordButton.setPadding(dp(18), dp(18), dp(18), dp(18));
        recordButton.setBackground(bg(0xFF8D2435, 0xFFFF8290, 50));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, -2, 1); rp.leftMargin = dp(10); controls.addView(recordButton, rp);
        recordButton.setOnClickListener(v -> toggleRecording());
        TextView close = label("CLOSE", 11, 0xFFD3E5F5, true); close.setPadding(dp(12), dp(14), dp(12), dp(14));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.topMargin = dp(10); overlay.addView(close, cp);
        close.setOnClickListener(v -> finish());
        setContentView(root);
        if (hasPermissions()) startCamera();
        else ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO}, REQUEST_PERMISSIONS);
    }

    private boolean hasPermissions() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }
    @Override public void onRequestPermissionsResult(int request, @NonNull String[] permissions, @NonNull int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == REQUEST_PERMISSIONS && hasPermissions()) startCamera();
        else { Toast.makeText(this, "Camera और Microphone permission आवश्यक है", Toast.LENGTH_LONG).show(); finish(); }
    }
    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview preview = new Preview.Builder().build(); preview.setSurfaceProvider(previewView.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build();
                Recorder recorder = new Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.HD)).build();
                videoCapture = VideoCapture.withOutput(recorder);
                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture, videoCapture);
                status.setText("LIVE CAMERA  •  HD VIDEO");
            } catch (Exception e) { status.setText("CAMERA START ERROR"); Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show(); }
        }, ContextCompat.getMainExecutor(this));
    }
    private String stamp() { return new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()); }
    private void takePhoto() {
        if (imageCapture == null) { Toast.makeText(this, "Camera तैयार नहीं है", Toast.LENGTH_SHORT).show(); return; }
        ContentValues values = new ContentValues(); values.put(MediaStore.MediaColumns.DISPLAY_NAME, "JARVIS_" + stamp() + ".jpg");
        values.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
        ImageCapture.OutputFileOptions options = new ImageCapture.OutputFileOptions.Builder(
                getContentResolver(), MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build();
        imageCapture.takePicture(options, ContextCompat.getMainExecutor(this), new ImageCapture.OnImageSavedCallback() {
            @Override public void onImageSaved(@NonNull ImageCapture.OutputFileResults result) {
                status.setText("PHOTO SAVED TO GALLERY"); Toast.makeText(CameraActivity.this, "Photo Gallery में सेव हुई", Toast.LENGTH_SHORT).show();
            }
            @Override public void onError(@NonNull ImageCaptureException error) {
                Toast.makeText(CameraActivity.this, "Photo save नहीं हुई: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }
    private void toggleRecording() {
        if (recordingNow) {
            if (recording != null) recording.stop();
            return;
        }
        if (videoCapture == null) { Toast.makeText(this, "Video camera तैयार नहीं है", Toast.LENGTH_SHORT).show(); return; }
        ContentValues values = new ContentValues(); values.put(MediaStore.MediaColumns.DISPLAY_NAME, "JARVIS_" + stamp() + ".mp4");
        values.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
        MediaStoreOutputOptions output = new MediaStoreOutputOptions.Builder(getContentResolver(), MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(values).build();
        Executor executor = ContextCompat.getMainExecutor(this);
        recording = videoCapture.getOutput().prepareRecording(this, output).withAudioEnabled().start(executor, event -> {
            if (event instanceof VideoRecordEvent.Start) {
                recordingNow = true; recordButton.setText("■  STOP"); status.setText("RECORDING  •  TAP STOP");
            } else if (event instanceof VideoRecordEvent.Finalize) {
                recordingNow = false; recording = null; recordButton.setText("●  RECORD");
                VideoRecordEvent.Finalize f = (VideoRecordEvent.Finalize) event;
                status.setText(f.hasError() ? "VIDEO SAVE ERROR" : "VIDEO SAVED TO GALLERY");
                Toast.makeText(this, f.hasError() ? "Video save नहीं हुई" : "Video Gallery में सेव हुई", Toast.LENGTH_LONG).show();
            }
        });
    }
    @Override protected void onStop() {
        if (recording != null) recording.stop();
        super.onStop();
    }
}
