package com.mbtlogistics.bilty;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * MBT Bilty: shows the two bilty (GR generator) HTML files in a WebView.
 * The bilty files are not inside the app (they hold customer details); they are
 * chosen once on the phone and kept in the app's private storage. Pages are served
 * from https://appassets.androidplatform.net/ so browser storage works normally.
 */
public class MainActivity extends Activity {
    static final String HOST = "appassets.androidplatform.net";
    static final String BASE = "https://" + HOST + "/";
    static final int PICK_BILTY = 1, PICK_INPUT = 2;

    WebView web;
    ValueCallback<Uri[]> fileCb;
    String pickBiz;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setTextZoom(100);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        web.addJavascriptInterface(new Bridge(), "MBTApp");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return serve(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (HOST.equals(u.getHost())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));   // other links open in the phone's browser
                } catch (Exception e) {
                    toast("Cannot open " + u);
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                v.evaluateJavascript(readAsset("web/bridge.js"), null);
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                if (p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(Intent.createChooser(i, "Choose file"), PICK_INPUT);
                } catch (Exception e) {
                    fileCb = null;
                    return false;
                }
                return true;
            }
        });

        web.setDownloadListener((url, ua, cd, mime, len) -> {
            if (url != null && url.startsWith("http")) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) {
                    toast("Cannot download " + url);
                }
            }
        });

        if (saved != null) web.restoreState(saved);
        else web.loadUrl(BASE + "home.html");
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    // ---------- pages ----------

    File bizFile(String biz) {
        if ("llp".equals(biz) || "mbt".equals(biz)) return new File(getFilesDir(), biz + ".html");
        return null;
    }

    WebResourceResponse serve(Uri u) {
        if (!HOST.equals(u.getHost())) return null;
        String path = u.getPath();
        if (path == null || path.equals("/")) path = "/home.html";
        try {
            InputStream in;
            if (path.equals("/llp.html") || path.equals("/mbt.html")) {
                File f = bizFile(path.substring(1, 4));
                if (f == null || !f.exists()) return notFound();
                in = new FileInputStream(f);
            } else {
                String name = path.substring(1);
                if (name.contains("..")) return notFound();
                in = getAssets().open("web/" + name);
            }
            String mime = path.endsWith(".png") ? "image/png" : path.endsWith(".js") ? "application/javascript" : "text/html";
            WebResourceResponse r = new WebResourceResponse(mime, "UTF-8", in);
            Map<String, String> h = new HashMap<>();
            h.put("Cache-Control", "no-store");
            r.setResponseHeaders(h);
            return r;
        } catch (IOException e) {
            return notFound();
        }
    }

    WebResourceResponse notFound() {
        WebResourceResponse r = new WebResourceResponse("text/plain", "UTF-8",
                new ByteArrayInputStream("Not found".getBytes(StandardCharsets.UTF_8)));
        r.setStatusCodeAndReasonPhrase(404, "Not Found");
        return r;
    }

    String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            return new String(readAll(in), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        return o.toByteArray();
    }

    void js(String code) {
        runOnUiThread(() -> web.evaluateJavascript(code, null));
    }

    void toast(String t) {
        runOnUiThread(() -> Toast.makeText(this, t, Toast.LENGTH_LONG).show());
    }

    // ---------- choosing the bilty files ----------

    /** Copies the chosen bilty file into the app. Returns null when OK, otherwise the reason. */
    String importBilty(String biz, Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return "Could not open the file.";
            byte[] data = readAll(in);
            String text = new String(data, StandardCharsets.UTF_8);
            String mark = "'" + biz + "Parties'";
            if (!text.contains(mark) || !text.contains("GR")) {
                return "llp".equals(biz)
                        ? "This is not the MBT Logistics LLP bilty file (MBT_LLP_GR_Generator.html)."
                        : "This is not the MBT Logistics (Prop.) bilty file (MBTProp._GR_Generator.html).";
            }
            File dest = bizFile(biz), tmp = new File(getFilesDir(), biz + ".tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(data);
            }
            if (!tmp.renameTo(dest)) return "Could not save the file in the app.";
            return null;
        } catch (Exception e) {
            return "Could not read the file: " + e.getMessage();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == PICK_INPUT) {
            if (fileCb == null) return;
            Uri[] r = null;
            if (res == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    r = new Uri[n];
                    for (int k = 0; k < n; k++) r[k] = data.getClipData().getItemAt(k).getUri();
                } else if (data.getData() != null) {
                    r = new Uri[]{data.getData()};
                }
            }
            fileCb.onReceiveValue(r);
            fileCb = null;
            return;
        }
        if (req == PICK_BILTY) {
            String biz = pickBiz;
            pickBiz = null;
            if (biz == null) return;
            if (res != RESULT_OK || data == null || data.getData() == null) {
                js("window.onPicked&&onPicked(" + JSONObject.quote(biz) + ",false,'')");
                return;
            }
            String msg = importBilty(biz, data.getData());
            js("window.onPicked&&onPicked(" + JSONObject.quote(biz) + "," + (msg == null) + "," + JSONObject.quote(msg == null ? "" : msg) + ")");
        }
    }

    // ---------- saving files (PDF, Excel, backup) and printing ----------

    void saveAndShare(String name, String mime, byte[] data) {
        if (name == null || name.trim().isEmpty()) name = "file";
        name = name.replaceAll("[\\\\/:*?\"<>|]", "-");
        if (mime == null || mime.isEmpty() || mime.equals("application/octet-stream")) {
            String n = name.toLowerCase(Locale.US);
            mime = n.endsWith(".pdf") ? "application/pdf"
                    : n.endsWith(".xlsx") ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                    : n.endsWith(".json") ? "application/json"
                    : n.endsWith(".png") ? "image/png"
                    : "application/octet-stream";
        }
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/MBT Bilty");
            Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (u == null) throw new IOException("cannot create the file");
            try (OutputStream o = getContentResolver().openOutputStream(u)) {
                if (o == null) throw new IOException("cannot write the file");
                o.write(data);
            }
            toast("Saved in Downloads / MBT Bilty: " + name);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType(mime);
            share.putExtra(Intent.EXTRA_STREAM, u);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(share, "Share " + name);
            runOnUiThread(() -> {
                try {
                    startActivity(chooser);
                } catch (Exception e) {
                    // saved anyway
                }
            });
        } catch (Exception e) {
            toast("Could not save " + name + ": " + e.getMessage());
        }
    }

    void doPrint(String title) {
        final String job = (title == null || title.trim().isEmpty()) ? "Bilty" : title.trim();
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        final PrintDocumentAdapter a = web.createPrintDocumentAdapter(job);
        PrintDocumentAdapter wrap = new PrintDocumentAdapter() {
            @Override
            public void onStart() {
                a.onStart();
            }

            @Override
            public void onLayout(PrintAttributes oldA, PrintAttributes newA, CancellationSignal c, LayoutResultCallback cb, Bundle extras) {
                a.onLayout(oldA, newA, c, cb, extras);
            }

            @Override
            public void onWrite(PageRange[] pages, ParcelFileDescriptor dest, CancellationSignal c, WriteResultCallback cb) {
                a.onWrite(pages, dest, c, cb);
            }

            @Override
            public void onFinish() {
                a.onFinish();
                js("window.dispatchEvent(new Event('afterprint'))");   // the bilty puts the page back after printing
            }
        };
        PrintAttributes at = new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build();
        pm.print(job, wrap, at);
    }

    /** Called from the pages' JavaScript as window.MBTApp. */
    class Bridge {
        @JavascriptInterface
        public String info(String biz) {
            File f = bizFile(biz);
            if (f == null || !f.exists()) return "";
            return new SimpleDateFormat("dd-MM-yyyy, hh:mm a", Locale.US).format(new Date(f.lastModified()));
        }

        @JavascriptInterface
        public void pick(String biz) {
            if (bizFile(biz) == null) return;
            pickBiz = biz;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(i, "Choose the bilty HTML file"), PICK_BILTY);
                } catch (Exception e) {
                    toast("No app found to choose files");
                }
            });
        }

        @JavascriptInterface
        public void saveFile(String name, String mime, String base64) {
            try {
                saveAndShare(name, mime, Base64.decode(base64, Base64.DEFAULT));
            } catch (Exception e) {
                toast("Could not save " + name);
            }
        }

        @JavascriptInterface
        public void print(String title) {
            runOnUiThread(() -> doPrint(title));
        }

        @JavascriptInterface
        public String version() {
            return "android " + Build.VERSION.RELEASE;
        }
    }
}
