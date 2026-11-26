package com.katary.pcremote;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private SharedPreferences prefs;
    private TextView status;
    private EditText ip, port, token, mac;
    private View settingsPanel;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("cfg", MODE_PRIVATE);

        status = findViewById(R.id.status);
        ip = findViewById(R.id.ip);
        port = findViewById(R.id.port);
        token = findViewById(R.id.token);
        mac = findViewById(R.id.mac);
        settingsPanel = findViewById(R.id.settingsPanel);

        ip.setText(prefs.getString("ip", ""));
        port.setText(prefs.getString("port", "8765"));
        token.setText(prefs.getString("token", ""));
        mac.setText(prefs.getString("mac", ""));

        findViewById(R.id.btnSettings).setOnClickListener(v ->
                settingsPanel.setVisibility(settingsPanel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));

        findViewById(R.id.btnSave).setOnClickListener(v -> {
            prefs.edit()
                    .putString("ip", ip.getText().toString().trim())
                    .putString("port", port.getText().toString().trim())
                    .putString("token", token.getText().toString().trim())
                    .putString("mac", mac.getText().toString().trim())
                    .apply();
            settingsPanel.setVisibility(View.GONE);
            ping();
        });

        Button sleep = findViewById(R.id.btnSleep);
        Button shutdown = findViewById(R.id.btnShutdown);
        Button restart = findViewById(R.id.btnRestart);
        Button lock = findViewById(R.id.btnLock);
        Button wake = findViewById(R.id.btnWake);
        shutdown.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#EF443B")));

        sleep.setOnClickListener(v -> send("sleep", "Suspendiendo PC…"));
        lock.setOnClickListener(v -> send("lock", "Bloqueando PC…"));
        shutdown.setOnClickListener(v -> confirm("¿Apagar el PC?", () -> send("shutdown", "Apagando PC…")));
        restart.setOnClickListener(v -> confirm("¿Reiniciar el PC?", () -> send("restart", "Reiniciando PC…")));
        shutdown.setOnLongClickListener(v -> { send("shutdown", "Apagando PC…"); return true; });
        restart.setOnLongClickListener(v -> { send("restart", "Reiniciando PC…"); return true; });
        wake.setOnClickListener(v -> wakeOnLan());

        if (prefs.getString("ip", "").isEmpty()) {
            settingsPanel.setVisibility(View.VISIBLE);
            setStatus("Configura la IP y la clave de tu PC", "#9AA0A6");
        } else {
            ping();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!prefs.getString("ip", "").isEmpty()) ping();
    }

    private void confirm(String msg, Runnable ok) {
        new AlertDialog.Builder(this)
                .setMessage(msg)
                .setPositiveButton("Sí", (d, w) -> ok.run())
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private String base() {
        String p = prefs.getString("port", "8765");
        if (p.isEmpty()) p = "8765";
        return "http://" + prefs.getString("ip", "") + ":" + p;
    }

    private void setStatus(String s, String color) {
        ui.post(() -> { status.setText(s); status.setTextColor(Color.parseColor(color)); });
    }

    private void ping() {
        setStatus("Conectando…", "#9AA0A6");
        io.execute(() -> {
            try {
                int code = request("/ping", "GET", 2500);
                if (code == 200) setStatus("● PC en línea (" + prefs.getString("ip", "") + ")", "#34C759");
                else if (code == 401) setStatus("● Clave incorrecta", "#FF9F0A");
                else setStatus("● Respuesta inesperada: " + code, "#FF9F0A");
            } catch (Exception e) {
                setStatus("● PC fuera de línea o agente no iniciado", "#EF443B");
            }
        });
    }

    private void send(String action, String label) {
        if (prefs.getString("ip", "").isEmpty()) {
            toast("Primero configura la IP del PC (⚙)");
            return;
        }
        getWindow().getDecorView().performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        setStatus(label, "#9AA0A6");
        io.execute(() -> {
            try {
                int code = request("/" + action, "POST", 4000);
                if (code == 200) { setStatus("✓ Orden enviada: " + action, "#34C759"); toast("✓ " + label); }
                else if (code == 401) { setStatus("● Clave incorrecta", "#FF9F0A"); toast("Clave incorrecta"); }
                else { setStatus("● Error " + code, "#FF9F0A"); toast("Error " + code); }
            } catch (Exception e) {
                setStatus("● No se pudo conectar con el PC", "#EF443B");
                toast("No se pudo conectar: " + e.getClass().getSimpleName());
            }
        });
    }

    private int request(String path, String method, int timeout) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(base() + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(timeout);
        c.setReadTimeout(timeout);
        c.setRequestProperty("X-Token", prefs.getString("token", ""));
        if ("POST".equals(method)) {
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(0);
        }
        int code = c.getResponseCode();
        try (InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream()) {
            if (in != null) while (in.read() != -1) { /* drenar */ }
        } catch (Exception ignored) { }
        c.disconnect();
        return code;
    }

    private void wakeOnLan() {
        String m = prefs.getString("mac", "").replaceAll("[^0-9A-Fa-f]", "");
        if (m.length() != 12) { toast("Configura la MAC del PC en ⚙ (12 dígitos hex)"); return; }
        io.execute(() -> {
            try {
                byte[] macB = new byte[6];
                for (int i = 0; i < 6; i++) macB[i] = (byte) Integer.parseInt(m.substring(i * 2, i * 2 + 2), 16);
                byte[] pkt = new byte[6 + 16 * 6];
                for (int i = 0; i < 6; i++) pkt[i] = (byte) 0xFF;
                for (int i = 6; i < pkt.length; i += 6) System.arraycopy(macB, 0, pkt, i, 6);
                try (DatagramSocket s = new DatagramSocket()) {
                    s.setBroadcast(true);
                    s.send(new DatagramPacket(pkt, pkt.length, InetAddress.getByName("255.255.255.255"), 9));
                    String ipStr = prefs.getString("ip", "");
                    int dot = ipStr.lastIndexOf('.');
                    if (dot > 0) {
                        InetAddress bc = InetAddress.getByName(ipStr.substring(0, dot) + ".255");
                        s.send(new DatagramPacket(pkt, pkt.length, bc, 9));
                    }
                }
                toast("Paquete de encendido enviado");
                ui.postDelayed(this::ping, 15000);
            } catch (Exception e) {
                toast("Error WOL: " + e.getMessage());
            }
        });
    }

    private void toast(String s) {
        ui.post(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show());
    }
}
