package dev.colorsetp.mistep;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.*;
import java.util.List;
import java.util.function.Consumer;

/** Host-owned Home replacement. Never changes the installed launcher's layout. */
final class WorkspaceHomePanel extends FrameLayout {
    private final Consumer<QuickApp> launch;
    private final LinearLayout content;
    private final TextView hint;
    private final GridView grid;
    private boolean loading;
    private boolean loaded;
    private int generation;
    private MiStepLayout lastLayout;
    private Bitmap lastWallpaper;

    WorkspaceHomePanel(Context context, Consumer<QuickApp> launch) {
        super(context);
        this.launch = launch;
        setClickable(true);
        setBackgroundColor(0xff20252b);
        setClipToOutline(true);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(18));
            }
        });
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(12), dp(20), dp(12));
        addView(content, new FrameLayout.LayoutParams(-1, -1));
        TextView heading = label("选择应用", 20);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(heading, new LinearLayout.LayoutParams(-1, dp(36)));
        hint = label("点按选择要在主屏打开的应用", 13);
        hint.setTextColor(0xffccd3dc);
        content.addView(hint, new LinearLayout.LayoutParams(-1, dp(28)));
        grid = new GridView(context);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(88));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(dp(8));
        grid.setHorizontalSpacing(dp(6));
        grid.setClipToPadding(false);
        grid.setScrollingCacheEnabled(false);
        grid.setAnimationCacheEnabled(false);
        grid.setVerticalFadingEdgeEnabled(false);
        content.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        setVisibility(GONE);
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private TextView label(String text, int sp) {
        TextView v = new TextView(getContext());
        v.setText(text); v.setTextSize(sp); v.setTextColor(0xfff4f6fa);
        v.setGravity(Gravity.CENTER_VERTICAL); return v;
    }

    void setGeometry(MiStepLayout layout, Bitmap wallpaper) {
        if (layout == lastLayout && wallpaper == lastWallpaper) return;
        lastLayout = layout; lastWallpaper = wallpaper;
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(layout.mainWidth, layout.mainHeight);
        p.leftMargin = layout.mainX; p.topMargin = layout.mainY;
        setLayoutParams(p);
        if (wallpaper != null && !wallpaper.isRecycled()) {
            setBackground(new WallpaperCropDrawable(wallpaper, layout.width, layout.height,
                    layout.mainX, layout.mainY, 0x99141b25));
        } else setBackgroundColor(0xff20252b);
        invalidateOutline();
    }

    void showHome() {
        setVisibility(VISIBLE);
        if (loaded || loading) return;
        loading = true;
        hint.setText("正在读取应用…");
        final int ticket = ++generation;
        new Thread(() -> {
            List<QuickApp> apps = null;
            final java.util.Map<QuickApp, Bitmap> icons = new java.util.HashMap<>();
            try { apps = QuickApp.loadLauncherOnly(getContext()); }
            catch (Throwable error) { android.util.Log.w("ColorSetpHome", "load apps", error); }
            if (apps != null) for (QuickApp app : apps) {
                if (app.icon == null) continue;
                try {
                    int size = dp(40);
                    Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
                    app.icon.setBounds(0, 0, size, size); app.icon.draw(canvas);
                    bitmap.prepareToDraw();
                    icons.put(app, bitmap);
                } catch (RuntimeException error) {
                    android.util.Log.w("ColorSetpHome", "prepare icon", error);
                }
            }
            final List<QuickApp> result = apps;
            post(() -> {
                if (ticket != generation) return;
                loading = false;
                if (result == null || result.isEmpty()) {
                    hint.setText("未能读取应用，点此重试");
                    hint.setOnClickListener(v -> showHome()); return;
                }
                loaded = true;
                hint.setText("点按应用在主屏打开 · 上下滑动查看更多");
                hint.setOnClickListener(null);
                grid.setAdapter(new BaseAdapter() {
                    public int getCount() { return result.size(); }
                    public Object getItem(int position) { return result.get(position); }
                    public long getItemId(int position) { return position; }
                    public View getView(int position, View recycled, ViewGroup parent) {
                        LinearLayout cell;
                        if (recycled instanceof LinearLayout) cell = (LinearLayout) recycled;
                        else {
                            cell = new LinearLayout(getContext()); cell.setOrientation(1);
                            cell.setGravity(Gravity.CENTER); cell.setPadding(dp(4), dp(6), dp(4), dp(6));
                            ImageView icon = new ImageView(getContext());
                            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                            cell.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
                            TextView name = label("", 12); name.setGravity(Gravity.CENTER);
                            name.setSingleLine(true); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, dp(24));
                            np.topMargin = dp(5); cell.addView(name, np);
                            cell.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1, dp(84)));
                        }
                        QuickApp entry = result.get(position);
                        if (cell.getTag() != entry) {
                            ((ImageView) cell.getChildAt(0)).setImageBitmap(icons.get(entry));
                            ((TextView) cell.getChildAt(1)).setText(entry.label);
                            cell.setContentDescription(entry.label);
                            cell.setTag(entry);
                        }
                        return cell;
                    }
                });
                grid.setOnItemClickListener((parent, view, position, id) -> launch.accept(result.get(position)));
            });
        }, "ColorSetpAppChooser").start();
    }
}
