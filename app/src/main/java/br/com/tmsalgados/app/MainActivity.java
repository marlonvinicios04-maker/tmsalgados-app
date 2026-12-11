package br.com.tmsalgados.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;

public class MainActivity extends Activity {

    // Endereço do site publicado. Se estiver sem internet, o app abre a cópia guardada no próprio APK.
    private static final String SITE = "https://tmsalgados.pages.dev/";
    private static final String HOST = "tmsalgados.pages.dev";
    private static final String OFFLINE = "file:///android_asset/www/index.html";

    private static final int ESCOLHER_ARQUIVO = 101;
    private WebView web;
    private boolean usandoOffline = false;
    private ValueCallback<Uri[]> retornoArquivo;
    private SharedPreferences dados;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#3A1A0B"));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMediaPlaybackRequiresUserGesture(false);

        dados = getSharedPreferences("agenda", MODE_PRIVATE);
        web.addJavascriptInterface(new Ponte(), "TMApp");

        // Permite escolher arquivos (ex.: importar backup da agenda)
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (retornoArquivo != null) retornoArquivo.onReceiveValue(null);
                retornoArquivo = callback;
                try {
                    startActivityForResult(params.createIntent(), ESCOLHER_ARQUIVO);
                } catch (Exception e) {
                    retornoArquivo = null;
                    return false;
                }
                return true;
            }
        });

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return abrirFora(request.getUrl());
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame() && !usandoOffline) {
                    usandoOffline = true;
                    view.loadUrl(OFFLINE);
                }
            }
        });

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(SITE);
        }
    }

    // Links do próprio app ficam dentro dele; WhatsApp, Instagram e outros abrem no app certo.
    private boolean abrirFora(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme();
        String host = uri.getHost() == null ? "" : uri.getHost();
        if (scheme.equals("file")) return false;
        if ((scheme.equals("https") || scheme.equals("http")) && host.equals(HOST)) return false;
        try {
            Intent i;
            if (scheme.equals("intent")) {
                i = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
            } else {
                i = new Intent(Intent.ACTION_VIEW, uri);
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Nenhum app encontrado para abrir este link.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível abrir o link.", Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    // Chamado pela página para compartilhar o comprovante (PNG ou PDF) com o WhatsApp.
    private class Ponte {
        // Armazenamento da agenda no próprio app (não se perde ao trocar entre online e offline)
        @JavascriptInterface
        public String ler(String chave) {
            return dados.getString(chave, null);
        }

        @JavascriptInterface
        public void salvar(String chave, String valor) {
            dados.edit().putString(chave, valor).apply();
        }

        // Compartilhar texto (ex.: link do catálogo digital) pelo WhatsApp ou outro app
        @JavascriptInterface
        public void compartilharTexto(String texto) {
            Intent envio = new Intent(Intent.ACTION_SEND);
            envio.setType("text/plain");
            envio.putExtra(Intent.EXTRA_TEXT, texto);
            final Intent escolha = Intent.createChooser(envio, "Compartilhar catálogo");
            runOnUiThread(() -> startActivity(escolha));
        }

        @JavascriptInterface
        public void compartilhar(String base64, String nome, String mime) {
            try {
                byte[] dados = Base64.decode(base64, Base64.DEFAULT);
                File pasta = new File(getCacheDir(), "comprovantes");
                if (!pasta.exists()) pasta.mkdirs();
                String seguro = nome == null ? "comprovante" : nome.replaceAll("[^A-Za-z0-9 ._-]", "");
                File arq = new File(pasta, seguro);
                FileOutputStream out = new FileOutputStream(arq);
                out.write(dados);
                out.close();
                Uri uri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".fileprovider", arq);
                Intent envio = new Intent(Intent.ACTION_SEND);
                envio.setType(mime == null ? "*/*" : mime);
                envio.putExtra(Intent.EXTRA_STREAM, uri);
                envio.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                final Intent escolha = Intent.createChooser(envio, "Enviar comprovante");
                runOnUiThread(() -> startActivity(escolha));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Não foi possível compartilhar o comprovante.", Toast.LENGTH_SHORT).show());
            }
        }
    }

    // Botão voltar: fecha janelas abertas e volta para o Início antes de sair do app.
    @Override
    public void onBackPressed() {
        String js = "(function(){var m=document.querySelector('.modal.on,.lb.on,.sheet.on,.drawer.on');"
                + "if(m){m.classList.remove('on');return 1}"
                + "if(location.hash&&location.hash!=='#apresentacao'){location.hash='apresentacao';return 1}"
                + "return 0})()";
        web.evaluateJavascript(js, valor -> {
            if (!"1".equals(valor)) MainActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == ESCOLHER_ARQUIVO) {
            if (retornoArquivo != null) {
                retornoArquivo.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
                retornoArquivo = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }
}
