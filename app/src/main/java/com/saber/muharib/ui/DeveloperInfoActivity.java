package com.saber.muharib.ui;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.saber.muharib.R;

public class DeveloperInfoActivity extends Activity {
    private Speech speech;

    private static final String HTML =
            "<!DOCTYPE html><html dir='rtl' lang='ar'><head><meta charset='utf-8'/>" +
            "<meta name='viewport' content='width=device-width, initial-scale=1'/>" +
            "<style>body{background:#0B1220;color:#F3F6FC;font-family:sans-serif;padding:16px;line-height:1.8;}" +
            "a{display:block;text-align:center;padding:10px;text-decoration:none;border-radius:5px;font-weight:bold;margin-top:6px;}" +
            "ul{list-style:none;padding:0;} li{padding:2px 0;}</style></head><body>" +
            "<h2 style=\"text-align:center; color:#007bff;\">معلومات عن مطور التطبيق</h2>" +
            "  <p><strong>الاسم الكامل:</strong> صابر عوض حسين أحمد الزبيري</p>" +
            "  <p><strong>اللقب:</strong> المبرمج الكفيف</p>" +
            "  <ul style=\"list-style:none; padding:0;\">" +
            "    <li><strong>قارئ قرآن</strong></li>" +
            "    <li>كفيف منذ الولادة</li>" +
            "    <li>بكالوريوس لغة عربية</li>" +
            "    <li>مبرمج – كاتب – منشد</li>" +
            "    <li><strong>الوصف:</strong> خبير مكفوفين في مجال التقنية ومطور تطبيقات Android</li>" +
            "    <li><strong>التخصص:</strong> تطوير تطبيقات الهاتف المحمول والمواقع الإلكترونية</li>" +
            "    <li><strong>الخبرة:</strong> أكثر من 5 سنوات في مجال التطوير</li>" +
            "  </ul>" +
            "  <h3 style=\"margin-top:20px; color:#28a745;\">وسائل التواصل</h3>" +
            "  <div style=\"display:flex; flex-wrap:wrap; gap:10px;\">" +
            "    <a href=\"tel:771674355\" style=\"flex:1; text-align:center; padding:10px; background:#ffc107; color:#000; text-decoration:none; border-radius:5px;\">📞 اتصال: 771674355</a>" +
            "    <a href=\"sms:771674355\" style=\"flex:1; text-align:center; padding:10px; background:#17a2b8; color:#fff; text-decoration:none; border-radius:5px;\">💬 رسالة نصية</a>" +
            "    <a href=\"https://api.whatsapp.com/send?phone=967735656056\" target=\"_blank\" style=\"flex:1; text-align:center; padding:10px; background:#25D366; color:#fff; text-decoration:none; border-radius:5px;\">💬 واتساب: 735656056</a>" +
            "    <a href=\"mailto:saberawid09@gmail.com\" target=\"_blank\" style=\"flex:1; text-align:center; padding:10px; background:#dc3545; color:#fff; text-decoration:none; border-radius:5px;\">📧 البريد: saberawid09@gmail.com</a>" +
            "  </div>" +
            "  <h3 style=\"margin-top:20px; color:#6f42c1;\">الحسابات الرسمية</h3>" +
            "  <div style=\"display:flex; flex-wrap:wrap; gap:10px;\">" +
            "    <a href=\"https://youtube.com/@saberal-zubiri7742\" target=\"_blank\" style=\"flex:1; text-align:center; padding:10px; background:#ff0000; color:#fff; text-decoration:none; border-radius:5px;\">📺 يوتيوب</a>" +
            "    <a href=\"https://www.facebook.com/profile.php?id=100012236148047\" target=\"_blank\" style=\"flex:1; text-align:center; padding:10px; background:#3b5998; color:#fff; text-decoration:none; border-radius:5px;\">🔵 فيسبوك</a>" +
            "    <a href=\"https://www.tiktok.com/@saberal_zubiry1994\" target=\"_blank\" style=\"flex:1; text-align:center; padding:10px; background:#000; color:#fff; text-decoration:none; border-radius:5px;\">🎵 تيك توك</a>" +
            "    <a href=\"https://www.instagram.com/saberawid099999563695120\" target=\"_blank\" style=\"flex:1; text-align:center; padding:10px; background:#C13584; color:#fff; text-decoration:none; border-radius:5px;\">📸 إنستغرام</a>" +
            "  </div></body></html>";

    private static final String SPEECH_TEXT =
            "معلومات عن مطور التطبيق. الاسم الكامل: صابر عوض حسين أحمد الزبيري. اللقب: المبرمج الكفيف. " +
            "قارئ قرآن، كفيف منذ الولادة، بكالوريوس لغة عربية، مبرمج، كاتب، منشد. " +
            "خبير مكفوفين في مجال التقنية ومطور تطبيقات أندرويد. " +
            "التخصص: تطوير تطبيقات الهاتف المحمول والمواقع الإلكترونية. الخبرة: أكثر من خمس سنوات في مجال التطوير. " +
            "وسائل التواصل: اتصال ٧٧١٦٧٤٣٥٥، واتساب ٧٣٥٦٥٦٠٥٦، البريد saberawid09 gmail com.";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_developer);
        speech = new Speech(this);

        WebView web = findViewById(R.id.web);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(false);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {}
                return true;
            }
        });
        web.loadDataWithBaseURL(null, HTML, "text/html", "UTF-8", null);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnRead).setOnClickListener(v -> speech.say(SPEECH_TEXT));
        speech.say(SPEECH_TEXT);
    }

    @Override
    protected void onDestroy() {
        if (speech != null) speech.destroy();
        super.onDestroy();
    }
}
