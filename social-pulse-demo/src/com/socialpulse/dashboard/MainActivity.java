package com.socialpulse.dashboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.Bundle;
import android.os.Handler;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    Dashboard view;
    SharedPreferences prefs;
    final Handler handler = new Handler();
    boolean running, paused, violet;
    int progress = 32, total = 284, points = 4850, page = 0;
    String accounts = "Atlas, Nova, Orion, Vega";
    String target = "Objectif quotidien";
    ArrayList<String> logs = new ArrayList<>();
    final Runnable tick = new Runnable() {
        public void run() {
            if (running && !paused) {
                progress++; total++; points += 5;
                log("Étape de démonstration " + progress + "/45");
                if (progress >= 45) { running = false; log("Session de démonstration terminée"); }
                save();
            }
            if (view != null) view.invalidate();
            handler.postDelayed(this, 2200);
        }
    };
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setStatusBarColor(0xff100e18); w.setNavigationBarColor(0xff100e18);
        prefs = getSharedPreferences("pulse", MODE_PRIVATE);
        accounts = prefs.getString("accounts", accounts);
        target = prefs.getString("target", target);
        progress = prefs.getInt("progress", progress);
        total = prefs.getInt("total", total);
        points = prefs.getInt("points", points);
        violet = prefs.getBoolean("violet", false);
        String old = prefs.getString("logs", "");
        if (!old.isEmpty()) for (String s : old.split("\n")) logs.add(s);
        if (logs.isEmpty()) {
            logs.add("Tableau de bord initialisé");
            logs.add("Données de démonstration chargées");
            logs.add("Profil local Atlas ajouté");
        }
        view = new Dashboard(); setContentView(view);
    }
    @Override protected void onResume() { super.onResume(); handler.postDelayed(tick, 2200); }
    @Override protected void onPause() { handler.removeCallbacks(tick); super.onPause(); }
    void log(String s) {
        String time = new java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new java.util.Date());
        logs.add(0, time + "  " + s);
        while (logs.size() > 60) logs.remove(logs.size()-1);
    }
    void save() {
        StringBuilder b = new StringBuilder();
        for (String s : logs) { if (b.length() > 0) b.append('\n'); b.append(s); }
        prefs.edit().putString("accounts", accounts).putString("target", target)
            .putInt("progress", progress).putInt("total", total).putInt("points", points)
            .putBoolean("violet", violet).putString("logs", b.toString()).apply();
    }
    void edit(String title, String value, boolean account) {
        EditText input = new EditText(this);
        input.setSingleLine(true); input.setText(value); input.setSelection(input.length());
        new AlertDialog.Builder(this).setTitle(title).setView(input)
            .setNegativeButton("Annuler", null).setPositiveButton("Enregistrer", (d, n) -> {
                String s = input.getText().toString().trim().replace(",", "");
                if (!s.isEmpty()) {
                    if (account) accounts = accounts.isEmpty() ? s : accounts + ", " + s;
                    else target = s;
                    log(account ? "Profil local ajouté : " + s : "Objectif modifié");
                    save(); view.invalidate();
                }
            }).show();
    }
    void confirm(String title, String message, Runnable action) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("Annuler", null).setPositiveButton("Confirmer", (d,n) -> {
                action.run(); save(); view.invalidate();
            }).show();
    }
    @Override public void onBackPressed() {
        if (page != 0) { page = 0; view.scroll = 0; view.invalidate(); }
        else super.onBackPressed();
    }
    class Dashboard extends View {
        final Paint p = new Paint(3);
        final ArrayList<Hit> hits = new ArrayList<>();
        final int bg = 0xff100e18, panel = 0xff201b2b, muted = 0xffa8a0b5, white = 0xfff7f2fa;
        float scale = 1, height, scroll, downY, downX, startScroll, content, homeScale=1;
        boolean dragging;
        class Hit { RectF rect; Runnable action; Hit(RectF r, Runnable a) { rect=r; action=a; } }
        Dashboard() { super(MainActivity.this); setContentDescription("Social Pulse, tableau de bord de démonstration"); }
        int red() { return violet ? 0xffb05cff : 0xffff416b; }
        int purple() { return violet ? 0xffe27aff : 0xffb55aff; }
        void paint(int color) {
            p.reset(); p.setAntiAlias(true); p.setColor(color);
            p.setTextAlign(Paint.Align.LEFT);
        }
        void rect(float x,float y,float w,float h,float r,int color) {
            paint(color); canvas.drawRoundRect(x,y,x+w,y+h,r,r,p);
        }
        Canvas canvas;
        void line(float x,float y,float x2,float y2,int color,float width) {
            paint(color); p.setStrokeWidth(width); p.setStrokeCap(Paint.Cap.ROUND); canvas.drawLine(x,y,x2,y2,p);
        }
        void text(String s,float x,float y,float size,int color,boolean bold) {
            paint(color); p.setTextSize(size); p.setTypeface(bold ? Typeface.create("sans-serif-medium", 1) : Typeface.create("sans-serif",0));
            canvas.drawText(s,x,y,p);
        }
        void center(String s,float x,float y,float size,int color,boolean bold) {
            paint(color); p.setTextSize(size); p.setTypeface(bold ? Typeface.create("sans-serif-medium",1) : Typeface.create("sans-serif",0));
            p.setTextAlign(Paint.Align.CENTER); canvas.drawText(s,x,y,p);
        }
        void gradient(float x,float y,float w,float h,float r,int a,int b) {
            paint(white); p.setShader(new LinearGradient(x,y,x+w,y+h,a,b,Shader.TileMode.CLAMP));
            canvas.drawRoundRect(x,y,x+w,y+h,r,r,p); p.setShader(null);
        }
        void card(float x,float y,float w,float h) {
            paint(red()); p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5); p.setAlpha(23);
            canvas.drawRoundRect(x,y,x+w,y+h,13,13,p);
            paint(white); p.setShader(new LinearGradient(x,y,x+w,y+h,
                new int[]{0xff743344,0xffe44268,0xff713c83,0xff58334c},
                new float[]{0f,.32f,.72f,1f},Shader.TileMode.CLAMP));
            canvas.drawRoundRect(x,y,x+w,y+h,12,12,p);
            paint(white); p.setShader(new LinearGradient(x,y,x+w*.65f,y+h,
                0xff291d2c,0xff181722,Shader.TileMode.CLAMP));
            canvas.drawRoundRect(x+1.2f,y+1.2f,x+w-1.2f,y+h-1.2f,11,11,p);
        }
        void glowLine(Path path, int color, float width) {
            for (int i=3;i>=0;i--) {
                paint(color); p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
                p.setStrokeWidth(width*(1+i*1.65f)); p.setAlpha(i==0?155:12+7*(3-i));
                canvas.drawPath(path,p);
            }
        }
        void trails(float x,float y,float span,float amplitude) {
            for (int side : new int[]{-1,1}) {
                for (int k=0;k<3;k++) {
                    Path q=new Path(); q.moveTo(x+side*12,y+k*3);
                    q.cubicTo(x+side*span*.32f,y-amplitude*(.8f+k*.18f),
                        x+side*span*.49f,y+amplitude*(.7f-k*.2f),
                        x+side*span*.69f,y-amplitude*.14f);
                    q.cubicTo(x+side*span*.82f,y-amplitude*.68f,
                        x+side*span*.91f,y+amplitude*.35f,x+side*span,y-amplitude*.27f);
                    glowLine(q,k==1?purple():red(),k==0?1.6f:.7f);
                }
            }
        }
        void sparks(float x,float y,float w,float h,int count) {
            for(int i=0;i<count;i++) {
                float px=x+((i*73+19)%101)/101f*w;
                float py=y+((i*47+31)%97)/97f*h;
                paint(i%3==0?purple():red()); p.setAlpha(45+(i*23)%115);
                canvas.drawCircle(px,py,i%4==0?1.4f:.65f,p);
            }
        }
        void hit(float x,float y,float w,float h,Runnable action) { hits.add(new Hit(new RectF(x,y,x+w,y+h),action)); }
        void icon(int type,float x,float y,int color) {
            paint(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            if (type==0) {
                canvas.drawCircle(x,y,8,p); canvas.drawLine(x-4,y+3,x,y-2,p); canvas.drawLine(x,y-2,x+4,y+1,p);
            } else if (type==1) {
                canvas.drawCircle(x,y,8,p); canvas.drawCircle(x,y,4,p); canvas.drawLine(x,y,x+9,y-9,p);
            } else if (type==2) {
                canvas.drawRoundRect(x-6,y-9,x+6,y+9,2,2,p);
                canvas.drawLine(x-3,y-3,x+3,y-3,p); canvas.drawLine(x-3,y+1,x+3,y+1,p);
            } else if (type==3) {
                canvas.drawCircle(x,y-4,4,p); canvas.drawArc(x-8,y+1,x+8,y+13,180,180,false,p);
            } else if (type==4) {
                canvas.drawOval(x-9,y-8,x+9,y+8,p);
                canvas.drawCircle(x-4,y-2,1.3f,p); canvas.drawCircle(x+1,y-4,1.3f,p); canvas.drawCircle(x+5,y,1.3f,p);
            } else if (type==5) {
                canvas.drawCircle(x,y,8,p); canvas.drawLine(x,y,x,y-5,p); canvas.drawLine(x,y,x+4,y+2,p);
            } else if (type==6) {
                Path q=new Path(); q.moveTo(x,y-9); q.lineTo(x+8,y-5); q.lineTo(x+6,y+4); q.lineTo(x,y+9); q.lineTo(x-6,y+4); q.lineTo(x-8,y-5); q.close(); canvas.drawPath(q,p);
            } else {
                canvas.drawRoundRect(x-8,y-7,x+8,y+7,3,3,p);
                canvas.drawLine(x-4,y-2,x+4,y-2,p); canvas.drawLine(x-4,y+2,x+2,y+2,p);
            }
        }
        void crest(float x,float y) {
            trails(x,y+4,116,15);
            for (int side : new int[]{-1,1}) {
                for (int i=0;i<4;i++) {
                    float d=i*8;
                    Path q=new Path(); q.moveTo(x+side*(15+d*.4f),y+13-d*.15f);
                    q.cubicTo(x+side*(36+d*.5f),y+7-d*.5f,x+side*(20+d*.7f),y-8-d*.5f,x+side*(30+d*.8f),y-24-d*.3f);
                    q.cubicTo(x+side*(29+d*.8f),y-12-d*.3f,x+side*(46+d*.7f),y-9-d*.2f,x+side*(37+d*.5f),y+7);
                    q.cubicTo(x+side*32,y+14,x+side*22,y+18,x+side*15,y+19); q.close();
                    paint(i%2==0 ? purple() : red());
                    p.setShader(new LinearGradient(x,y-30,x+side*50,y+18,
                        i%2==0?0xffd58aff:0xffff5c83,0xff57224f,Shader.TileMode.CLAMP));
                    p.setAlpha(235-i*16); canvas.drawPath(q,p);
                    glowLine(q,i%2==0?purple():red(),.55f);
                }
            }
            for(int r=26;r>=19;r-=2) {
                paint(red()); p.setAlpha(12); canvas.drawCircle(x,y,r,p);
            }
            paint(red()); canvas.drawCircle(x,y,17,p);
            paint(0xfff5d9e6); canvas.drawArc(x-15,y-15,x+15,y+15,0,180,true,p);
            line(x-15,y,x+15,y,0xff301323,2.5f);
            rect(x-3,y+16,6,10,2,0xffedc5dc);
        }
        void stat(float x,float y,int type,String label,String value,String sub) {
            card(x,y,169,69); icon(type,x+22,y+25,red());
            text(label,x+39,y+20,10,muted,true); text(value,x+39,y+42,19,white,true);
            text(sub,x+39,y+57,10,purple(),false);
        }
        void button(float x,float y,float w,String label,int color,Runnable action) {
            if(label.contains("Démarrer")) {
                paint(red()); p.setAlpha(45); canvas.drawRoundRect(x-2,y-2,x+w+2,y+38,11,11,p);
                gradient(x,y,w,36,9,red(),purple());
            } else {
                gradient(x,y,w,36,9,color,0xff382238);
                rect(x+1,y+1,w-2,34,8,0xff291c30);
            }
            center(label,x+w/2,y+23,12,white,true); hit(x,y,w,36,action);
        }
        void home() {
            crest(188,37);
            text("SOCIAL PULSE / DASHBOARD",20,99,20,white,true);
            text("CENTRE DE CONTRÔLE  /  V1.1",21,118,11,purple(),true);
            icon(6,348,102,red());
            rect(20,130,139,26,8,0xff292336);
            paint(0xff55d8aa); canvas.drawCircle(32,143,3.5f,p);
            text("Mode local · démo",41,147,11,white,false);
            card(20,170,350,72);
            text("PROFILS LOCAUX",32,189,11,muted,true);
            String[] a=accounts.isEmpty() ? new String[0] : accounts.split(", ");
            for (int i=0;i<Math.min(a.length,7);i++) {
                float x=44+i*43;
                paint(i%2==0 ? red() : purple()); p.setAlpha(55); canvas.drawCircle(x,215,17,p);
                paint(i%2==0 ? red() : purple()); canvas.drawCircle(x,215,14,p);
                paint(0xff30243a); canvas.drawCircle(x,215,12,p);
                center(a[i].isEmpty() ? "?" : a[i].substring(0,1).toUpperCase(Locale.getDefault()),x,219,12,white,true);
                paint(0xff50d9aa); canvas.drawCircle(x+10,225,3,p);
            }
            hit(20,170,350,72,() -> go(3));
            card(20,254,350,220);
            canvas.save(); canvas.clipRect(22,295,368,443);
            trails(195,368,157,28); sparks(31,298,327,143,27);
            canvas.restore();
            text("SESSION DE DÉMONSTRATION",33,275,12,white,true);
            text(running ? (paused ? "EN PAUSE" : "EN COURS") : "PRÊTE",33,291,10,purple(),true);
            float cx=195, cy=369, r=62;
            for(int k=5;k>=1;k--) {
                paint(k%2==0?purple():red()); p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(9+k*3); p.setAlpha(10+k*2);
                canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360f*Math.min(progress,45)/45f,false,p);
            }
            paint(0xff42304e); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(9); canvas.drawCircle(cx,cy,r,p);
            paint(white); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(9);
            p.setShader(new SweepGradient(cx,cy,new int[]{purple(),red(),purple()},null));
            canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360f*Math.min(progress,45)/45f,false,p); p.setShader(null);
            paint(0xffffb5ef); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f); p.setAlpha(145);
            canvas.drawArc(cx-r-2,cy-r-2,cx+r+2,cy+r+2,-90,360f*Math.min(progress,45)/45f,false,p);
            center(progress+" / 45",cx,cy-1,27,purple(),true);
            center("ÉTAPES",cx,cy+18,11,muted,true);
            center("Progression locale",cx,cy+34,10,muted,false);
            icon(5,39,454,purple()); text("Session simulée · 2,2 s / étape",55,458,11,muted,false);
            stat(20,486,0,"ÉTAPES",""+total,"Total local");
            stat(201,486,7,"POINTS",String.format(Locale.FRANCE,"%,d",points),"Démo");
            stat(20,565,5,"ÉTAT",running && !paused ? "Actif" : "En attente","Session locale");
            stat(201,565,6,"PROGRESSION",(int)(progress*100/45)+" %","Sur 45 étapes");
            card(20,646,350,110);
            text("ACTIVITÉ RÉCENTE",32,665,11,purple(),true);
            for (int i=0;i<Math.min(3,logs.size());i++) {
                String s=logs.get(i); if (s.length()>49) s=s.substring(0,48)+"…";
                text(s,33,686+i*18,10,muted,false);
            }
            hit(20,646,350,110,() -> go(2));
            button(20,769,110,"Ⅱ  Pause",purple(),() -> { if(running) { paused=!paused; log(paused?"Session en pause":"Session reprise"); save(); } });
            button(140,769,110,"▶  Démarrer",red(),() -> { if(progress>=45) progress=0; running=true; paused=false; log("Session démarrée"); save(); });
            button(260,769,110,"■  Arrêter",red(),() -> { running=false; paused=false; log("Session arrêtée"); save(); });
            content=820;
        }
        void go(int n) { page=n; scroll=0; invalidate(); }
        void section() {
            String[] names={"","Cibles","Journal","Profils","Apparence"};
            crest(195,40); text(names[page],20,104,27,white,true);
            text("SOCIAL PULSE  /  ESPACE LOCAL",21,124,11,purple(),true);
            if (page==1) {
                card(20,146,350,90); text("OBJECTIF DE DÉMONSTRATION",32,168,11,muted,true);
                text(target.length()>32?target.substring(0,32)+"…":target,32,199,18,white,true);
                button(20,250,150,"Modifier",red(),() -> edit("Modifier l’objectif",target,false));
                text("Cet objectif reste sur cet appareil.",22,312,13,muted,false); content=350;
            } else if (page==2) {
                card(20,146,350,Math.max(75,40+logs.size()*22));
                text("ÉVÉNEMENTS LOCAUX",32,168,11,purple(),true);
                for(int i=0;i<logs.size();i++) {
                    String s=logs.get(i); if(s.length()>50) s=s.substring(0,49)+"…";
                    text(s,32,193+i*22,11,muted,false);
                }
                float y=160+Math.max(75,40+logs.size()*22);
                button(20,y,160,"Vider le journal",red(),() -> confirm("Vider le journal","Supprimer les événements locaux ?",() -> logs.clear()));
                content=y+50;
            } else if (page==3) {
                String[] a=accounts.isEmpty()?new String[0]:accounts.split(", ");
                for(int i=0;i<a.length;i++) {
                    float y=146+i*54; card(20,y,350,46);
                    text(a[i],34,y+28,16,white,true);
                    final int index=i; text("Retirer",310,y+28,11,red(),true);
                    hit(285,y,85,46,() -> confirm("Retirer le profil","Retirer ce profil local ?",() -> {
                        ArrayList<String> list=new ArrayList<>(java.util.Arrays.asList(accounts.split(", ")));
                        if(index<list.size()) list.remove(index);
                        accounts=android.text.TextUtils.join(", ",list); log("Profil local retiré");
                    }));
                }
                float y=154+a.length*54;
                button(20,y,160,"+ Ajouter",red(),() -> edit("Nouveau profil local","",true)); content=y+55;
            } else {
                card(20,146,350,85); text("THÈME ACTUEL",32,168,11,muted,true);
                text(violet?"Violet électrique":"Rouge et violet",32,199,18,white,true);
                button(20,246,175,"Changer le thème",purple(),() -> { violet=!violet; save(); });
                content=300;
            }
        }
        @Override protected void onDraw(Canvas c) {
            canvas=c; scale=getWidth()/390f; height=getHeight()/scale;
            if(scale<=0) return;
            homeScale=Math.max(.88f,Math.min(1f,(height-62)/820f));
            c.drawColor(bg); c.save(); c.scale(scale,scale);
            paint(white); p.setShader(new RadialGradient(345,100,250,0x304b1c50,0x00100e18,Shader.TileMode.CLAMP));
            c.drawRect(0,0,390,height,p); p.setShader(null);
            paint(white); p.setShader(new RadialGradient(4,height*.55f,170,0x40541635,0x00100e18,Shader.TileMode.CLAMP));
            c.drawRect(0,0,390,height,p); p.setShader(null);
            hits.clear(); c.save(); c.clipRect(0,0,390,height-62); c.translate(0,-scroll);
            if(page==0) {
                c.scale(1,homeScale); home(); content=820*homeScale;
            } else section();
            c.restore();
            scroll=Math.max(0,Math.min(scroll,Math.max(0,content-(height-62))));
            rect(0,height-62,390,62,0,0xff1a1623); line(0,height-62,390,height-62,0xff433047,1);
            String[] labels={"Accueil","Cibles","Journal","Profils","Thème"};
            for(int i=0;i<5;i++) {
                float x=39+i*78; int color=i==page?red():muted;
                if(i==page) rect(x-25,height-62,50,2,1,red());
                icon(i,x,height-39,color); center(labels[i],x,height-13,10,color,i==page);
            }
            c.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float x=e.getX()/scale, y=e.getY()/scale;
            if(e.getAction()==MotionEvent.ACTION_DOWN) { downX=x; downY=y; startScroll=scroll; dragging=false; return true; }
            if(e.getAction()==MotionEvent.ACTION_MOVE) {
                if(Math.abs(y-downY)>6) dragging=true;
                if(dragging && downY<height-62) {
                    scroll=Math.max(0,Math.min(startScroll+downY-y,Math.max(0,content-height+62))); invalidate();
                }
                return true;
            }
            if(e.getAction()==MotionEvent.ACTION_UP && !dragging) {
                if(y>=height-62) { go(Math.max(0,Math.min(4,(int)(x/78)))); return true; }
                float localY=page==0?(y+scroll)/homeScale:y+scroll;
                for(Hit h : new ArrayList<>(hits)) if(h.rect.contains(x,localY)) { h.action.run(); invalidate(); return true; }
            }
            return true;
        }
    }
}
