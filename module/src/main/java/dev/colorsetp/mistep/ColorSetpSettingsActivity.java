package dev.colorsetp.mistep;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Switch;
import android.widget.ScrollView;

/** Local preferences only; the LSPosed host reads them after unlock. */
public final class ColorSetpSettingsActivity extends Activity {
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved); setTitle("ColorSetp");
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout page = new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(pad,pad,pad,pad);
        TextView title = new TextView(this); title.setText("一步工作区");title.setTextSize(28);page.addView(title);
        TextView subtitle = new TextView(this);subtitle.setText("1.0-April(27) · ColorOS 17");subtitle.setTextSize(14);subtitle.setPadding(0,pad/2,0,pad);page.addView(subtitle);
        Switch start = new Switch(this);start.setText("开机自启");start.setTextSize(18);
        start.setChecked(getSharedPreferences("preferences",MODE_PRIVATE).getBoolean("auto_start",false));
        ColorSetpStartupConfig.publish(this,start.isChecked());
        start.setOnCheckedChangeListener((v,checked)->{
            getSharedPreferences("preferences",MODE_PRIVATE).edit().putBoolean("auto_start",checked).apply();
            ColorSetpStartupConfig.publish(this,checked);
        });page.addView(start);
        TextView help = new TextView(this);help.setTextSize(16);help.setPadding(0,pad,0,pad);
        help.setText("开启后，重启并首次解锁时自动进入一步。\n\n从屏幕上角向内斜滑，达到斜滑距离即进入。\n\n副窗口：轻点操作；按住后拖向主窗口交换，拖到其他副窗口互换位置。\n\n双击顶部 ColorSetp 标题，退出并返回当前主屏应用。\n\n需要在 LSPosed 启用模块，并勾选系统框架、系统界面、设置。");page.addView(help);
        TextView credit = new TextView(this);credit.setText("基于 JIUSIS/MiStep 移植；原创 ColorSetp 图标。\nLicenseRef-MiStep-NC-SA-1.0，许可和来源见安装包 assets/mistep/licenses。");credit.setTextSize(12);page.addView(credit);
        ScrollView scroll = new ScrollView(this);scroll.addView(page);setContentView(scroll);
    }
}
