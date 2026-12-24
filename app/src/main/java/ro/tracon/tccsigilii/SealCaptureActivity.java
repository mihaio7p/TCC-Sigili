package ro.tracon.tccsigilii;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.journeyapps.barcodescanner.CaptureManager;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;

public class SealCaptureActivity extends AppCompatActivity {

    public static final String EXTRA_CUSTOM_PROMPT = "TCC_SCAN_PROMPT";

    private CaptureManager capture;
    private DecoratedBarcodeView barcodeScannerView;
    private Button btnTorch;
    private boolean torchOn = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_seal_capture);

        barcodeScannerView = findViewById(R.id.zxing_barcode_scanner);
        if (barcodeScannerView.getStatusView() != null) {
            barcodeScannerView.getStatusView().setVisibility(View.GONE);
        }

        TextView tvPrompt = findViewById(R.id.tv_scan_prompt);
        String prompt = getIntent().getStringExtra(EXTRA_CUSTOM_PROMPT);
        if (prompt != null && !prompt.trim().isEmpty()) {
            tvPrompt.setText(prompt);
        }

        btnTorch = findViewById(R.id.btn_torch);
        boolean hasFlash = getApplicationContext().getPackageManager()
                .hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH);
        if (!hasFlash) {
            btnTorch.setVisibility(View.GONE);
        } else {
            btnTorch.setOnClickListener(v -> {
                torchOn = !torchOn;
                if (torchOn) {
                    barcodeScannerView.setTorchOn();
                    btnTorch.setText("Lanternă: PORNITĂ");
                } else {
                    barcodeScannerView.setTorchOff();
                    btnTorch.setText("Lanternă: OPRITĂ");
                }
            });
        }

        Button btnCancel = findViewById(R.id.btn_cancel_scan);
        btnCancel.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });

        capture = new CaptureManager(this, barcodeScannerView);
        capture.initializeFromIntent(getIntent(), savedInstanceState);
        capture.decode();
    }

    @Override
    protected void onResume() {
        super.onResume();
        capture.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        capture.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        capture.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        capture.onSaveInstanceState(outState);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        return barcodeScannerView.onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        capture.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }
}
