package com.harbi.tv.server;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

public class LocalPhoneServer {
    public static final int PORT = 8080;
    private ServerSocket serverSocket;
    private volatile boolean isRunning = false;
    private final String requiredPin;
    private final PhoneCommandListener listener;

    public interface PhoneCommandListener {
        void onSearchFromPhone(String query);
        void onPlayUrlFromPhone(String url);
        void onAddonAddedFromPhone(String addonUrl);
        void onTmdbKeyUpdatedFromPhone(String apiKey);
    }

    public LocalPhoneServer(String pin, PhoneCommandListener listener) {
        this.requiredPin = pin;
        this.listener = listener;
    }

    public void start() {
        if (isRunning) return;
        isRunning = true;
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                while (isRunning) {
                    Socket client = serverSocket.accept();
                    handleClient(client);
                }
            } catch (Exception ignored) {}
        }).start();
    }

    public void stop() {
        isRunning = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (Exception ignored) {}
    }

    private void handleClient(Socket client) {
        new Thread(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                 OutputStream out = client.getOutputStream()) {

                String requestLine = in.readLine();
                if (requestLine == null) return;

                String headerLine;
                while ((headerLine = in.readLine()) != null && !headerLine.isEmpty()) {}

                if (requestLine.startsWith("GET /api?")) {
                    String queryPart = requestLine.split(" ")[1].substring(5);
                    String providedPin = "";
                    String actionKey = "";
                    String actionVal = "";

                    for (String param : queryPart.split("&")) {
                        String[] kv = param.split("=", 2);
                        if (kv.length == 2) {
                            String key = kv[0];
                            String val = URLDecoder.decode(kv[1], "UTF-8").trim();
                            if ("pin".equals(key)) {
                                providedPin = val;
                            } else {
                                actionKey = key;
                                actionVal = val;
                            }
                        }
                    }

                    if (!requiredPin.equals(providedPin)) {
                        sendHttpResponse(out, "200 OK", "text/plain; charset=utf-8", "❌ رمز التحقق (PIN) غير صحيح!");
                        return;
                    }

                    String responseMsg = "تم التنفيذ";
                    if ("search".equals(actionKey) && listener != null) {
                        listener.onSearchFromPhone(actionVal);
                        responseMsg = "✅ تم إرسال البحث للتلفزيون: " + actionVal;
                    } else if ("play".equals(actionKey) && listener != null) {
                        if (!isHttpUrl(actionVal)) {
                            responseMsg = "❌ الرابط يجب أن يبدأ بـ http:// أو https://";
                        } else {
                            listener.onPlayUrlFromPhone(actionVal);
                            responseMsg = "▶️ جاري تشغيل الرابط على التلفزيون...";
                        }
                    } else if ("addon".equals(actionKey) && listener != null) {
                        if (!isHttpUrl(actionVal)) {
                            responseMsg = "❌ رابط الإضافة يجب أن يبدأ بـ http:// أو https://";
                        } else {
                            listener.onAddonAddedFromPhone(actionVal);
                            responseMsg = "☁️ تم حفظ الإضافة السحابية بنجاح!";
                        }
                    } else if ("tmdb".equals(actionKey) && listener != null) {
                        listener.onTmdbKeyUpdatedFromPhone(actionVal);
                        responseMsg = "🔑 تم تحديث مفتاح TMDB بنجاح!";
                    }
                    sendHttpResponse(out, "200 OK", "text/plain; charset=utf-8", responseMsg);
                } else if (requestLine.startsWith("GET / ")) {
                    sendHttpResponse(out, "200 OK", "text/html; charset=utf-8", getWebControllerHtml());
                } else {
                    sendHttpResponse(out, "404 Not Found", "text/plain; charset=utf-8", "Not Found");
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private boolean isHttpUrl(String url) {
        return url != null && (url.startsWith("http://") || url.startsWith("https://"));
    }

    private void sendHttpResponse(OutputStream out, String status, String contentType, String body) throws Exception {
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 " + status + "\r\n" +
                "Content-Type: " + contentType + "\r\n" +
                "Content-Length: " + bodyBytes.length + "\r\n" +
                "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(bodyBytes);
        out.flush();
    }

    public static String getDeviceIpAddress() {
        try {
            for (NetworkInterface intf : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!intf.isUp() || intf.isLoopback()) continue;
                for (InetAddress addr : Collections.list(intf.getInetAddresses())) {
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        String ip = addr.getHostAddress();
                        if (ip != null && !ip.startsWith("127.")) {
                            return ip;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return "192.168.1.X";
    }

    private String getWebControllerHtml() {
        return "<!DOCTYPE html><html dir='rtl' lang='ar'><head><meta charset='UTF-8'>" +
               "<meta name='viewport' content='width=device-width, initial-scale=1.0'>" +
               "<title>Harbi TV - التحكم من الهاتف</title>" +
               "<style>" +
               "body{background:#0A0F1D;color:#fff;font-family:sans-serif;padding:20px;max-width:500px;margin:auto;}" +
               "h2{color:#F5B942;text-align:center;} .card{background:#151E36;padding:18px;border-radius:12px;margin-bottom:16px;border:1px solid #2A3655;}" +
               "input{width:100%;padding:12px;border-radius:8px;border:1px solid #3A4B75;background:#0E1528;color:#fff;margin-top:8px;box-sizing:border-box;font-size:16px;}" +
               "button{width:100%;padding:12px;border-radius:8px;border:none;background:#F5B942;color:#0A0F1D;font-weight:bold;font-size:16px;margin-top:10px;cursor:pointer;}" +
               "#status{text-align:center;color:#00E5FF;margin-bottom:14px;font-weight:bold;}" +
               "</style></head><body>" +
               "<h2>📺 ريموت Harbi TV الذكي</h2>" +
               "<div id='status'>أدخل رمز PIN الظاهر على شاشة التلفزيون للإرسال</div>" +
               "<div class='card'><label>🔐 رمز الحماية (PIN):</label>" +
               "<input id='pin' type='number' placeholder='أدخل الرمز المكون من 4 أرقام'></div>" +
               "<div class='card'><label>🔍 بحث سريع عن فيلم أو مسلسل:</label>" +
               "<input id='q' placeholder='اكتب اسم الفيلم بالعربي أو الإنجليزي...'>" +
               "<button onclick=\"send('search', document.getElementById('q').value)\">ابحث على التلفزيون</button></div>" +
               "<div class='card'><label>▶️ تشغيل رابط مباشر (MP4 / M3U8):</label>" +
               "<input id='u' placeholder='الصق رابط الفيديو المباشر هنا...'>" +
               "<button onclick=\"send('play', document.getElementById('u').value)\">تشغيل فوري على الشاشة</button></div>" +
               "<div class='card'><label>☁️ إضافة مصدر سحابي (Stremio Addon URL):</label>" +
               "<input id='a' placeholder='https://.../manifest.json'>" +
               "<button onclick=\"send('addon', document.getElementById('a').value)\">حفظ الإضافة في التطبيق</button></div>" +
               "<div class='card'><label>🔑 تحديث مفتاح TMDB API الخاص بك:</label>" +
               "<input id='t' placeholder='الصق مفتاح TMDB API هنا...'>" +
               "<button onclick=\"send('tmdb', document.getElementById('t').value)\">حفظ مفتاح TMDB</button></div>" +
               "<script>function send(k,v){var p=document.getElementById('pin').value;if(!p){alert('أدخل رمز PIN أولاً');return;}if(!v)return;fetch('/api?pin='+encodeURIComponent(p)+'&'+k+'='+encodeURIComponent(v)).then(r=>r.text()).then(t=>{document.getElementById('status').innerText=t;});}</script>" +
               "</body></html>";
    }
}
