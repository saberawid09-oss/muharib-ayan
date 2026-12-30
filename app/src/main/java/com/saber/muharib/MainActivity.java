package com.saber.muharib;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.saber.muharib.R;

import com.saber.muharib.game.Config;
import com.saber.muharib.net.NetworkManager;
import com.saber.muharib.ui.DeveloperInfoActivity;
import com.saber.muharib.ui.GameActivity;
import com.saber.muharib.ui.Speech;

public class MainActivity extends Activity {
    private Speech speech;
    private SharedPreferences prefs;
    private boolean voiceOn = true;
    private boolean sfxOn = true;
    private float sensitivity = 1f;
    private String playerName = "المحارب صابر";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("saber", MODE_PRIVATE);
        voiceOn = prefs.getBoolean("voice", true);
        sfxOn = prefs.getBoolean("sfx", true);
        sensitivity = prefs.getFloat("sens", 1f);
        playerName = prefs.getString("name", "المحارب صابر");

        speech = new Speech(this);
        speech.setEnabled(voiceOn);
        speech.say(Config.INTRO_MESSAGE);
        speech.vibrate(120);

        findViewById(R.id.btnSolo).setOnClickListener(v -> {
            speech.say("بدأ وضع اللعب الفردي");
            launch(GameActivity.MODE_SOLO, "", Config.NET_PORT, "");
        });
        findViewById(R.id.btnHost).setOnClickListener(v -> showHostDialog());
        findViewById(R.id.btnJoin).setOnClickListener(v -> showJoinDialog(false));
        findViewById(R.id.btnOnline).setOnClickListener(v -> showOnlineDialog());
        findViewById(R.id.btnDev).setOnClickListener(v -> {
            speech.say("معلومات المطور، المبرمج صابر الزبيري");
            startActivity(new Intent(this, DeveloperInfoActivity.class));
        });
        findViewById(R.id.btnSettings).setOnClickListener(v -> showSettings());
    }

    private EditText field(String hint, String value, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setInputType(inputType);
        et.setTextColor(getResources().getColor(R.color.text_main));
        et.setHintTextColor(getResources().getColor(R.color.text_dim));
        et.setBackgroundColor(getResources().getColor(R.color.panel_light));
        et.setPadding(24, 20, 24, 20);
        et.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_LTR);
        et.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        return et;
    }

    private LinearLayout form(String title, EditText... fields) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(28, 20, 28, 12);
        box.setLayoutDirection(LinearLayout.LAYOUT_DIRECTION_RTL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(getResources().getColor(R.color.gold));
        t.setTextSize(17);
        t.setPadding(0, 0, 0, 12);
        box.addView(t);
        for (EditText f : fields) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = 10;
            box.addView(f, lp);
        }
        return box;
    }

    private void showHostDialog() {
        String ip = NetworkManager.localIp(this);
        new AlertDialog.Builder(this)
                .setTitle("إنشاء غرفة محلية")
                .setMessage("عنوانك: " + ip + ":" + Config.NET_PORT +
                        "\nانشر هذا العنوان لأصدقائك على نفس شبكة Wi-Fi أو نقطة الاتصال، ثم اضغط ابدأ.")
                .setPositiveButton("ابدأ الاستضافة", (d, w) -> {
                    speech.say("تم إنشاء غرفة اللعب على عنوان " + ip);
                    launch(GameActivity.MODE_HOST, ip, Config.NET_PORT, "");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showJoinDialog(boolean online) {
        EditText addr = field("عنوان المضيف (مثال 192.168.43.1)", online ? "ayan-relay.example.com" : "192.168.43.1",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText port = field("المنفذ", String.valueOf(online ? 5556 : Config.NET_PORT), InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(this)
                .setView(form(online ? "الانضمام عبر خادم الإنترنت" : "الانضمام لغرفة محلية", addr, port))
                .setPositiveButton("انضمام", (d, w) -> {
                    int p;
                    try { p = Integer.parseInt(port.getText().toString().trim()); }
                    catch (Exception e) { p = online ? 5556 : Config.NET_PORT; }
                    launch(online ? GameActivity.MODE_RELAY_JOIN : GameActivity.MODE_JOIN,
                            addr.getText().toString().trim(), p, "");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showOnlineDialog() {
        EditText relay = field("عنوان خادم الترحيل", "ayan-relay.example.com",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        EditText port = field("المنفذ", "5556", InputType.TYPE_CLASS_NUMBER);
        EditText code = field("رمز الغرفة (مثال AYAN2026)", "AYAN2026",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        new AlertDialog.Builder(this)
                .setTitle("اللعب عبر الإنترنت")
                .setMessage("للعب عبر الإنترنت شغّل خادم الترحيل (relay-server/server.js) على خادم عام، أو استخدم خادماً متاحاً، ثم أنشئ غرفة برمز مشترك.")
                .setView(form("إعدادات غرفة الإنترنت", relay, port, code))
                .setPositiveButton("إنشاء غرفة", (d, w) -> {
                    int p;
                    try { p = Integer.parseInt(port.getText().toString().trim()); }
                    catch (Exception e) { p = 5556; }
                    launch(GameActivity.MODE_RELAY_HOST, relay.getText().toString().trim(), p,
                            code.getText().toString().trim().toUpperCase());
                })
                .setNeutralButton("الانضمام لغرفة", (d, w) -> showJoinDialog(true))
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(28, 20, 28, 12);
        box.setLayoutDirection(LinearLayout.LAYOUT_DIRECTION_RTL);

        EditText name = field("اسم المحارب", playerName, InputType.TYPE_CLASS_TEXT);
        box.addView(name);

        EditText sens = field("حساسية النظر (0.5 – 2.0)", String.valueOf(sensitivity), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(sens);

        final boolean[] v = {voiceOn};
        final boolean[] s = {sfxOn};
        final boolean[] blind = {prefs.getBoolean("blind", true)};
        final boolean[] sysReader = {prefs.getBoolean("use_sys_reader", true)};

        Button bVoice = new Button(this);
        bVoice.setText(voiceOn ? "التعليق الصوتي: مُفعّل" : "التعليق الصوتي: مُعطّل");
        bVoice.setOnClickListener(x -> { v[0]=!v[0]; bVoice.setText(v[0]?"التعليق الصوتي: مُفعّل":"التعليق الصوتي: مُعطّل"); speech.setEnabled(v[0]); if(v[0]) speech.say("تم تفعيل التعليق الصوتي"); });
        box.addView(bVoice);

        Button bSfx = new Button(this);
        bSfx.setText(sfxOn ? "المؤثرات الصوتية: مُفعّلة" : "المؤثرات الصوتية: مُعطّلة");
        bSfx.setOnClickListener(x -> { s[0]=!s[0]; bSfx.setText(s[0]?"المؤثرات الصوتية: مُفعّلة":"المؤثرات الصوتية: مُعطّلة"); });
        box.addView(bSfx);

        Button bBlind = new Button(this);
        bBlind.setText(blind[0] ? "وضع المكفوفين (رادار/مساعدة تصويب): مُفعّل" : "وضع المكفوفين: مُعطّل");
        bBlind.setOnClickListener(x -> { blind[0]=!blind[0]; bBlind.setText(blind[0]?"وضع المكفوفين (رادار/مساعدة تصويب): مُفعّل":"وضع المكفوفين: مُعطّل"); speech.say(blind[0]?"تم تفعيل وضع المكفوفين":"تم تعطيل وضع المكفوفين"); });
        box.addView(bBlind);

        Button bSys = new Button(this);
        bSys.setText(sysReader[0] ? "استخدام قارئ الشاشة الخاص بالجهاز: مُفعّل" : "استخدام قارئ الشاشة الخاص بالجهاز: مُعطّل (قارئ اللعبة)");
        bSys.setOnClickListener(x -> { sysReader[0]=!sysReader[0]; bSys.setText(sysReader[0]?"استخدام قارئ الشاشة الخاص بالجهاز: مُفعّل":"استخدام قارئ الشاشة الخاص بالجهاز: مُعطّل (قارئ اللعبة)"); speech.setUseSystemReader(sysReader[0]); speech.say(sysReader[0]?"سيتم استخدام قارئ الشاشة الخاص بالجهاز عند توفره":"سيتم استخدام قارئ اللعبة الداخلي"); });
        box.addView(bSys);

        new AlertDialog.Builder(this)
                .setTitle("الإعدادات")
                .setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    voiceOn = v[0]; sfxOn = s[0];
                    try { sensitivity = Math.max(0.4f, Math.min(2.5f, Float.parseFloat(sens.getText().toString().trim()))); }
                    catch (Exception e) { sensitivity = 1f; }
                    playerName = name.getText().toString().trim();
                    if (playerName.isEmpty()) playerName = "المحارب صابر";
                    prefs.edit().putBoolean("voice", voiceOn).putBoolean("sfx", sfxOn)
                            .putBoolean("blind", blind[0]).putBoolean("use_sys_reader", sysReader[0])
                            .putFloat("sens", sensitivity).putString("name", playerName).apply();
                    speech.say("تم حفظ الإعدادات");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void launch(int mode, String address, int port, String code) {
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra(GameActivity.EXTRA_MODE, mode);
        i.putExtra(GameActivity.EXTRA_ADDRESS, address);
        i.putExtra(GameActivity.EXTRA_PORT, port);
        i.putExtra(GameActivity.EXTRA_CODE, code);
        i.putExtra(GameActivity.EXTRA_NAME, playerName);
        i.putExtra(GameActivity.EXTRA_SENS, sensitivity);
        startActivity(i);
    }

    @Override
    protected void onDestroy() {
        if (speech != null) speech.destroy();
        super.onDestroy();
    }
}
