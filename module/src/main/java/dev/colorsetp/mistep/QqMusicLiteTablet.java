package dev.colorsetp.mistep;

import android.content.Context;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import java.util.LinkedHashMap;
import java.util.Map;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Optional, version-gated layout adapter. Keeps the app's views and listeners. */
final class QqMusicLiteTablet {
    private static final String KEY="colorsetp.music.layout";
    static void install(ClassLoader cl) {
        try {
            Class<?> fragment=XposedHelpers.findClass(
                "com.tencent.qqmusiclite.activity.player.song.PlayerSongFragment",cl);
            XposedBridge.hookAllMethods(fragment,"onCreateView",new XC_MethodHook(){
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if(!(p.getResult() instanceof ViewGroup)) return;
                    ViewGroup root=(ViewGroup)p.getResult();
                    try {
                        if(!"1.3.6".equals(root.getContext().getPackageManager()
                                .getPackageInfo("com.tencent.qqmusiclite",0).versionName)) return;
                        ensureAlbumTarget(p.thisObject,root,cl);
                        Layout layout=new Layout(root);
                        XposedHelpers.setAdditionalInstanceField(p.thisObject,KEY,layout);
                        layout.install();
                    } catch(Throwable error){XposedBridge.log("ColorSetp music adapter declined: "+error);}
                }
            });
            XposedHelpers.findAndHookMethod(fragment,"B",new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    Layout layout=(Layout)XposedHelpers.getAdditionalInstanceField(p.thisObject,KEY);
                    if(layout!=null && layout.update()) p.setResult(null);
                }
            });
            XposedBridge.hookAllMethods(fragment,"onDestroyView",new XC_MethodHook(){
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    Layout layout=(Layout)XposedHelpers.removeAdditionalInstanceField(p.thisObject,KEY);
                    if(layout!=null) layout.close();
                }
            });
        } catch(Throwable error){XposedBridge.log("ColorSetp music hooks unavailable: "+error);}
    }
    private static void ensureAlbumTarget(Object fragment,ViewGroup root,ClassLoader cl) {
        Configuration configuration=root.getResources().getConfiguration();
        if(configuration.orientation!=Configuration.ORIENTATION_LANDSCAPE
                || configuration.smallestScreenWidthDp<550)return;
        Object binding=XposedHelpers.getObjectField(fragment,"k");
        if(binding==null || XposedHelpers.getObjectField(binding,"O")!=null)return;
        // 1.3.6's land XML omits song_pic_anim. Its own l0() loader returns
        // immediately when binding.O is null. Restore that missing native target
        // before onViewCreated connects the song observer; never fetch art ourselves.
        View cover=(View)XposedHelpers.getObjectField(binding,"B");
        int id=root.getResources().getIdentifier("song_pic_anim","id","com.tencent.qqmusiclite");
        if(cover==null||cover.getParent()!=root||id==0)return;
        android.widget.ImageView image=(android.widget.ImageView)XposedHelpers.newInstance(
                XposedHelpers.findClass("androidx.appcompat.widget.AppCompatImageView",cl),root.getContext());
        image.setId(id);image.setVisibility(View.INVISIBLE);
        image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        ViewGroup.LayoutParams params=(ViewGroup.LayoutParams)XposedHelpers.newInstance(
                cover.getLayoutParams().getClass(),1,1);
        root.addView(image,root.indexOfChild(cover),params);
        XposedHelpers.setObjectField(binding,"O",image);
        XposedBridge.log("ColorSetp music missing native album target restored");
    }
    private static final class Layout implements View.OnLayoutChangeListener,View.OnAttachStateChangeListener {
        final ViewGroup root;
        final Map<View,ViewGroup.LayoutParams> original=new LinkedHashMap<>();
        final Map<String,View> named=new LinkedHashMap<>();
        final int[] padding;
        boolean enabled,observing,failed;
        int width=-1,height=-1;
        final ContentObserver observer=new ContentObserver(new Handler(Looper.getMainLooper())){
            @Override public void onChange(boolean self){update();}
        };
        Layout(ViewGroup root) {
            this.root=root;
            padding=new int[]{root.getPaddingLeft(),root.getPaddingTop(),root.getPaddingRight(),root.getPaddingBottom()};
            for(int i=0;i<root.getChildCount();i++) {
                View view=root.getChildAt(i);
                original.put(view,view.getLayoutParams());
                if(view.getId()!=View.NO_ID) named.put(root.getResources().getResourceEntryName(view.getId()),view);
            }
            for(String id:new String[]{"song_pic","song_name_wrapper","song_singer","song_lyric",
                    "panel_group","song_progress_bar","bottom_control_panel","timeStamp","timeTotal"})
                if(!named.containsKey(id)) throw new IllegalArgumentException("missing "+id);
            for(String id:new String[]{"song_control_play_mode","song_control_pre","song_control_play",
                    "song_control_play_animate","song_control_next","song_control_play_list",
                    "panel_cast","panel_download","panel_comment","panel_more"}) {
                int resource=root.getResources().getIdentifier(id,"id","com.tencent.qqmusiclite");
                View view=root.findViewById(resource);
                if(view!=null){named.put(id,view);original.put(view,view.getLayoutParams());}
            }
            // Verified 1.3.6 R8 field mapping: d=leftToLeft, h=topToTop.
            // Version and required-view gates reject other layouts before mutation.
            Object probe=XposedHelpers.newInstance(root.getChildAt(0).getLayoutParams().getClass(),1,1);
            XposedHelpers.setIntField(probe,"d",0);
            XposedHelpers.setIntField(probe,"h",0);
        }
        void install(){root.addOnLayoutChangeListener(this);root.addOnAttachStateChangeListener(this);
            if(root.isAttachedToWindow())onViewAttachedToWindow(root);update();}
        boolean active() {
            if(failed) return false;
            Configuration c=root.getResources().getConfiguration();
            if(c.orientation!=Configuration.ORIENTATION_LANDSCAPE || c.smallestScreenWidthDp<550)return false;
            try {
                long now=System.currentTimeMillis();
                return MiStepImePolicy.suppressAutomaticFloating(Settings.Global.getString(
                    root.getContext().getContentResolver(),"colorsetp_zoom"),
                    now-android.os.SystemClock.elapsedRealtime(),now);
            }catch(Throwable denied){return false;}
        }
        boolean update() {
            boolean next=active();
            if(!next){if(enabled)restore();return false;}
            enabled=true;
            int w=root.getWidth(),h=root.getHeight();
            if(w<=h || h<=0)return true;
            if(w==width&&h==height)return true;
            try {
                float d=root.getResources().getDisplayMetrics().density;
                int p=Math.round(Math.min(w*.035f,32*d));
                int cover=Math.round(Math.min(h*.68f,w*.36f));
                int x=p+cover+p, rw=w-x-p;
                root.setPadding(0,0,0,0);
                for(Map.Entry<String,View> e:named.entrySet())
                    if(e.getKey().startsWith("vertical_")||e.getKey().startsWith("guideline_"))
                        place(e.getKey(),0,0,0,0);
                place("song_pic",p,(h-cover)/2,cover,cover);
                place("song_pic_anim",p,(h-cover)/2,cover,cover);
                place("song_name_wrapper",x,Math.round(h*.10f),rw,Math.round(h*.10f));
                place("song_singer",x,Math.round(h*.22f),rw,Math.round(h*.07f));
                place("song_lyric",x,Math.round(h*.32f),rw,Math.round(h*.07f));
                place("panel_group",x,Math.round(h*.43f),rw,Math.round(h*.08f));
                place("song_progress_bar",x,Math.round(h*.56f),rw,Math.round(h*.06f));
                place("timeStamp",x,Math.round(h*.63f),rw/2,Math.round(h*.05f));
                place("timeTotal",x+rw-Math.round(60*d),Math.round(h*.63f),Math.round(60*d),Math.round(h*.05f));
                place("bottom_control_panel",x,Math.round(h*.72f),rw,Math.round(h*.14f));
                int controlHeight=Math.round(h*.14f);
                String[] controls={"song_control_play_mode","song_control_pre","song_control_play",
                    "song_control_next","song_control_play_list"};
                for(int i=0;i<controls.length;i++) {
                    int size=Math.round(Math.min(controlHeight*(i==2?.90f:.58f),rw*.14f));
                    int bx=Math.round(rw*(.05f+i*.225f))-size/2;
                    place(controls[i],bx,(controlHeight-size)/2,size,size);
                    if(i==2)place("song_control_play_animate",bx,(controlHeight-size)/2,size,size);
                }
                int panelHeight=Math.round(h*.08f),small=Math.round(panelHeight*.85f);
                String[] actions={"panel_cast","panel_download","panel_comment","panel_more"};
                for(int i=0;i<actions.length;i++)place(actions[i],Math.round(rw*(.05f+i*.30f))-small/2,
                    (panelHeight-small)/2,small,small);
                place("bottomTips",x,Math.round(h*.91f),rw,Math.round(h*.07f));
                int icon=Math.round(Math.min(36*d,h*.07f));
                place("song_sick",p+cover/3-icon/2,Math.round(h*.88f),icon,icon);
                place("song_favor",p+cover*2/3-icon/2,Math.round(h*.88f),icon,icon);
                width=w;height=h;
                XposedBridge.log("ColorSetp music two-column layout "+w+"x"+h);
                return true;
            }catch(Throwable error){failed=true;restore();XposedBridge.log("ColorSetp music layout restored: "+error);return false;}
        }
        void place(String name,int x,int y,int w,int h) {
            View view=named.get(name);if(view==null)return;
            ViewGroup.MarginLayoutParams lp=(ViewGroup.MarginLayoutParams)XposedHelpers.newInstance(
                original.get(view).getClass(),w,h);
            XposedHelpers.setIntField(lp,"d",0);XposedHelpers.setIntField(lp,"h",0);
            lp.leftMargin=x;lp.topMargin=y;view.setLayoutParams(lp);
        }
        void restore(){
            for(Map.Entry<View,ViewGroup.LayoutParams> e:original.entrySet())e.getKey().setLayoutParams(e.getValue());
            root.setPadding(padding[0],padding[1],padding[2],padding[3]);enabled=false;width=height=-1;
        }
        public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){update();}
        public void onViewAttachedToWindow(View v){if(!observing){try{
            root.getContext().getContentResolver().registerContentObserver(Settings.Global.getUriFor("colorsetp_zoom"),false,observer);
            observing=true;}catch(Throwable ignored){}}update();}
        public void onViewDetachedFromWindow(View v){if(observing){root.getContext().getContentResolver().unregisterContentObserver(observer);observing=false;}}
        void close(){onViewDetachedFromWindow(root);root.removeOnLayoutChangeListener(this);root.removeOnAttachStateChangeListener(this);}
    }
}
