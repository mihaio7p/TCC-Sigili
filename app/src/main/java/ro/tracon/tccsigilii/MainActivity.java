package ro.tracon.tccsigilii;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowInsetsControllerCompat;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private WebView printWebView;
    private String activeScanPurpose = "seal";

    private final ActivityResultLauncher<ScanOptions> barcodeLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                String purpose = activeScanPurpose != null ? activeScanPurpose : "seal";
                if (result.getContents() != null) {
                    String code = result.getContents().trim();
                    String js = "window.onNativeScanResult && window.onNativeScanResult("
                            + JSONObject.quote(purpose) + ", " + JSONObject.quote(code) + ");";
                    webView.post(() -> webView.evaluateJavascript(js, null));
                } else {
                    String js = "window.onNativeScanCancel && window.onNativeScanCancel("
                            + JSONObject.quote(purpose) + ");";
                    webView.post(() -> webView.evaluateJavascript(js, null));
                }
            });

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        webView.loadUrl("file:///android_asset/index.html");

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                webView.evaluateJavascript("window.handleAndroidBack ? window.handleAndroidBack() : false", value -> {
                    if (!"true".equals(value)) {
                        finish();
                    }
                });
            }
        });
    }

    private void applySystemBarTheme(boolean isLight) {
        Window window = getWindow();
        int bgColor = isLight ? Color.parseColor("#F1F5F9") : Color.parseColor("#000000");
        window.setStatusBarColor(bgColor);
        window.setNavigationBarColor(bgColor);
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, window.getDecorView());
        controller.setAppearanceLightStatusBars(isLight);
        controller.setAppearanceLightNavigationBars(isLight);
    }

    public class AndroidBridge {

        @JavascriptInterface
        public boolean isAndroidApp() {
            return true;
        }

        @JavascriptInterface
        public void startScan(String purpose, String prompt) {
            runOnUiThread(() -> {
                activeScanPurpose = purpose != null ? purpose : "seal";
                ScanOptions options = new ScanOptions();
                options.setCaptureActivity(SealCaptureActivity.class);
                options.setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES);
                options.setOrientationLocked(true);
                options.setBeepEnabled(false);
                options.setBarcodeImageEnabled(false);
                options.addExtra(SealCaptureActivity.EXTRA_CUSTOM_PROMPT,
                        prompt != null ? prompt : "Încadrează codul de bare / QR");
                barcodeLauncher.launch(options);
            });
        }

        @JavascriptInterface
        public void vibrate(String patternType) {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            if ("alert".equals(patternType)) {
                long[] timings = {0, 120, 80, 140, 80, 180};
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1));
            } else if ("ok".equals(patternType)) {
                long[] timings = {0, 45, 50, 75};
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1));
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        }

        @JavascriptInterface
        public void setTheme(String theme) {
            runOnUiThread(() -> applySystemBarTheme("light".equals(theme)));
        }

        @JavascriptInterface
        public void exportFile(String filename, String content, String mimeType) {
            runOnUiThread(() -> {
                try {
                    File dir = new File(getCacheDir(), "exports");
                    if (!dir.exists()) dir.mkdirs();
                    String safeName = filename.replaceAll("[^a-zA-Z0-9._-]", "_");
                    File outFile = new File(dir, safeName);
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        fos.write(content.getBytes(StandardCharsets.UTF_8));
                    }
                    Uri uri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            outFile
                    );
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType(mimeType != null ? mimeType : "text/plain");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
                    shareIntent.putExtra(Intent.EXTRA_SUBJECT, safeName);
                    shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(shareIntent, "Exportă " + safeName));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Eroare export: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void printReport(String htmlContent, String jobName) {
            runOnUiThread(() -> {
                try {
                    WebView pw = new WebView(MainActivity.this);
                    pw.setWebViewClient(new WebViewClient() {
                        @Override
                        public void onPageFinished(WebView view, String url) {
                            PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                            if (pm != null) {
                                String title = (jobName != null && !jobName.isEmpty()) ? jobName : "Raport TCC Sigilii";
                                PrintDocumentAdapter adapter = view.createPrintDocumentAdapter(title);
                                pm.print(title, adapter, new PrintAttributes.Builder()
                                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                                        .build());
                            }
                            printWebView = null;
                        }
                    });
                    printWebView = pw;
                    pw.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Eroare printare: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }
    }
}
