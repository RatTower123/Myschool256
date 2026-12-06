package com.rattower.myschoolhelpers;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String API_KEY = "AIzaSyCgg94UKKmOVaI49N3eo5rdJ8hbicAw69A";
    private static final String DB = "https://myschool-871fe-default-rtdb.firebaseio.com/";
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private String idToken = "", uid = "", displayName = "", role = "";
    private JSONObject profile = new JSONObject(), grades = new JSONObject(), students = new JSONObject();
    private LinearLayout root, content, nav;
    private TextView title, subtitle;
    private int blue = Color.rgb(38, 103, 180), ink = Color.rgb(35, 49, 69), muted = Color.rgb(112, 128, 148);
    private String page = "Главная";

    @Override public void onCreate(Bundle b) { super.onCreate(b); getWindow().setStatusBarColor(Color.WHITE); getWindow().setNavigationBarColor(Color.WHITE); getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR); showLogin(); }

    private GradientDrawable bg(int color, int radius) { GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    private int dp(int v) { return (int)(v*getResources().getDisplayMetrics().density); }
    private TextView text(String s,int size,int color,boolean bold) { TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t; }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void pad(View v,int a) { v.setPadding(dp(a),dp(a),dp(a),dp(a)); }
    private void showLogin() {
        root=column(); root.setBackgroundColor(Color.rgb(241,245,250)); ScrollView sc=new ScrollView(this); LinearLayout body=column(); body.setGravity(Gravity.CENTER_HORIZONTAL); body.setPadding(dp(24),dp(55),dp(24),dp(30));
        TextView logo=text("mySCHOOL",27,blue,true); logo.setGravity(Gravity.CENTER); body.addView(logo); TextView cap=text("РАБОЧЕЕ ПРОСТРАНСТВО",11,muted,true); cap.setGravity(Gravity.CENTER); LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.topMargin=dp(8); body.addView(cap,cp);
        LinearLayout card=column(); card.setBackground(bg(Color.WHITE,18)); card.setElevation(dp(3)); pad(card,22); LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(-1,-2); clp.topMargin=dp(38); body.addView(card,clp);
        card.addView(text("Вход для сотрудников",22,ink,true)); TextView desc=text("Для учителей и помощников класса",14,muted,false); LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(-1,-2); dlp.topMargin=dp(7); card.addView(desc,dlp);
        EditText email=field("Электронная почта",false); EditText pass=field("Пароль",true); addField(card,"Электронная почта",email); addField(card,"Пароль",pass);
        Button login=button("Войти"); LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(-1,dp(50)); blp.topMargin=dp(20); card.addView(login,blp);
        TextView note=text("Доступ открывается только аккаунтам с назначенной ролью учителя или помощника. Регистрация выполняется через основной портал mySCHOOL.",12,muted,false); note.setGravity(Gravity.CENTER); LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(-1,-2); nlp.topMargin=dp(20); body.addView(note,nlp);
        TextView error=text("",13,Color.rgb(180,55,55),false); error.setGravity(Gravity.CENTER); card.addView(error);
        login.setOnClickListener(v->{String e=email.getText().toString().trim(),p=pass.getText().toString(); if(e.isEmpty()||p.isEmpty()){error.setText("Введите почту и пароль.");return;} login.setEnabled(false); login.setText("Входим…"); error.setText(""); io.execute(()->{try{JSONObject auth=post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="+API_KEY,new JSONObject().put("email",e).put("password",p).put("returnSecureToken",true)); idToken=auth.getString("idToken");uid=auth.getString("localId"); JSONObject prof=get("users/"+uid+".json"); if(prof==null||prof==JSONObject.NULL)throw new Exception("Профиль не найден. Сначала зарегистрируйтесь на основном портале."); profile=prof;role=prof.optString("role","pending");displayName=prof.optString("displayName",e); if(!allowed(role))throw new Exception("Доступ закрыт. В приложении могут работать только учителя и помощники. Ваша роль: "+roleLabel(role)); main.post(()->{loadData();showApp();});}catch(Exception ex){main.post(()->{error.setText(message(ex));login.setEnabled(true);login.setText("Войти");});}});});
        sc.addView(body); root.addView(sc); setContentView(root);
    }
    private EditText field(String hint,boolean secret){EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(15);e.setHint(hint);e.setPadding(dp(13),0,dp(13),0);e.setBackground(bg(Color.rgb(248,250,253),9));if(secret)e.setInputType(129);else e.setInputType(33);return e;}
    private void addField(LinearLayout c,String label,EditText e){TextView l=text(label,13,ink,true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(18);c.addView(l,lp);LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,dp(50));ep.topMargin=dp(7);c.addView(e,ep);}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextColor(Color.WHITE);b.setTextSize(15);b.setAllCaps(false);b.setBackground(bg(blue,10));return b;}
    private boolean allowed(String r){return "teacher".equals(r)||"assistant".equals(r)||"deputy".equals(r)||"admin".equals(r);}
    private String roleLabel(String r){switch(r){case "teacher":return "Учитель";case "assistant":return "Помощник";case "deputy":return "Заместитель";case "admin":return "Администратор";default:return "Не назначена";}}
    private void loadData(){io.execute(()->{try{JSONObject g=get("grades.json");JSONObject s=get("students.json");grades=g==null?new JSONObject():g;students=s==null?new JSONObject():s;main.post(()->{if(content!=null)renderPage();});}catch(Exception ignored){}});}
    private void showApp(){root=column();root.setBackgroundColor(Color.rgb(243,246,250));LinearLayout header=column();header.setBackgroundColor(Color.WHITE);header.setPadding(dp(20),dp(17),dp(20),dp(15));rowHeader(header);root.addView(header);ScrollView sc=new ScrollView(this);content=column();content.setPadding(dp(16),dp(17),dp(16),dp(22));sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));nav=row();nav.setBackgroundColor(Color.WHITE);nav.setPadding(dp(5),dp(7),dp(5),dp(7));root.addView(nav);setContentView(root);renderPage();renderNav();}
    private void rowHeader(LinearLayout h){LinearLayout r=row();ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.ic_launcher);mark.setScaleType(ImageView.ScaleType.CENTER_CROP);mark.setBackground(bg(Color.WHITE,10));r.addView(mark,new LinearLayout.LayoutParams(dp(42),dp(42)));LinearLayout c=column();c.setPadding(dp(11),0,0,0);c.addView(text("mySCHOOL",19,blue,true));c.addView(text("Панель сотрудников",11,muted,false));r.addView(c,new LinearLayout.LayoutParams(0,-2,1));TextView logout=text("Выйти",13,blue,true);logout.setOnClickListener(v->{idToken="";uid="";showLogin();});r.addView(logout);h.addView(r);title=text("Главная",22,ink,true);subtitle=text(displayName+" · "+roleLabel(role),12,muted,false);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=dp(17);h.addView(title,tp);h.addView(subtitle);}
    private void renderNav(){nav.removeAllViews();String[] items={"Главная","Журнал","Ученики","Документы","Профиль"};String[] icons={"⌂","▦","♙","▤","○"};for(int i=0;i<items.length;i++){final String item=items[i];LinearLayout cell=column();cell.setGravity(Gravity.CENTER);TextView ic=text(icons[i],19,item.equals(page)?blue:muted,true);ic.setGravity(Gravity.CENTER);TextView tx=text(item,10,item.equals(page)?blue:muted,item.equals(page));tx.setGravity(Gravity.CENTER);cell.addView(ic);cell.addView(tx);cell.setOnClickListener(v->{page=item;renderNav();renderPage();});nav.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}}
    private void card(LinearLayout parent,String heading,String body){LinearLayout c=column();c.setBackground(bg(Color.WHITE,15));c.setPadding(dp(16),dp(15),dp(16),dp(15));c.addView(text(heading,15,ink,true));TextView b=text(body,13,muted,false);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(7);c.addView(b,p);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(11);parent.addView(c,cp);}
    private void renderPage(){if(content==null)return;content.removeAllViews();if("Главная".equals(page)){content.addView(text("Здравствуйте, "+displayName+"!",19,ink,true));TextView hint=text("Ваше рабочее пространство класса",13,muted,false);content.addView(hint);LinearLayout stats=row();stats.addView(stat("Оценки",String.valueOf(grades.length())));stats.addView(stat("Ученики",String.valueOf(students.length())));content.addView(stats);card(content,"Журнал","Просматривайте отметки и посещаемость класса. Данные загружаются из общей базы mySCHOOL.");card(content,"Задачи и объявления","Здесь будет отображаться рабочая информация, доступная вашей роли.");card(content,"Синхронизация","Приложение использует тот же аккаунт и базу данных, что и основной портал.");}
        else if("Журнал".equals(page)){content.addView(text("Журнал класса",20,ink,true));content.addView(text("Записи из общей базы grades",12,muted,false));if(grades.length()==0)card(content,"Пока нет записей","В базе ещё нет оценок или посещаемости.");else{int shown=0;java.util.Iterator<String> it=grades.keys();while(it.hasNext()&&shown<100){String k=it.next();JSONObject g=grades.optJSONObject(k);if(g==null)continue;String val=g.optString("value","—");String who=g.optString("studentName","Ученик");String subj=g.optString("subject",g.optString("kind",""));String date=g.optString("date","");card(content,who+" · "+val,subj+"   "+date);shown++;}}}
        else if("Ученики".equals(page)){content.addView(text("Ученики",20,ink,true));content.addView(text("Список из общей базы students",12,muted,false));if(students.length()==0)card(content,"Список пока пуст","Ученики появятся после загрузки данных.");else{int shown=0;java.util.Iterator<String> it=students.keys();while(it.hasNext()&&shown<150){String k=it.next();Object o=students.opt(k);String n=o instanceof JSONObject?((JSONObject)o).optString("name",((JSONObject)o).optString("fullName","Ученик")):String.valueOf(o);card(content,n,"Участник класса");shown++;}}}
        else if("Документы".equals(page)){content.addView(text("Документы",20,ink,true));card(content,"Документы класса","Раздел подготовлен. Подключение загрузки и скачивания файлов из Firebase Storage будет следующим этапом.");}
        else{content.addView(text("Профиль",20,ink,true));card(content,displayName,roleLabel(role));card(content,"Учётная запись","UID: "+uid);Button out=button("Выйти из аккаунта");content.addView(out);out.setOnClickListener(v->{idToken="";uid="";showLogin();});}}
    private View stat(String label,String value){LinearLayout c=column();c.setBackground(bg(Color.WHITE,14));c.setPadding(dp(13),dp(14),dp(13),dp(14));c.addView(text(value,24,blue,true));c.addView(text(label,12,muted,false));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(0,dp(14),dp(8),dp(14));c.setLayoutParams(p);return c;}
    private JSONObject post(String url,JSONObject data)throws Exception{return request(url,"POST",data);}
    private JSONObject get(String path)throws Exception{return request(DB+path+"?auth="+URLEncoder.encode(idToken,"UTF-8"),"GET",null);}
    private JSONObject request(String url,String method,JSONObject data)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(15000);if(data!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream o=c.getOutputStream()){o.write(data.toString().getBytes(StandardCharsets.UTF_8));}}int code=c.getResponseCode();InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);String response=new String(out.toByteArray(),StandardCharsets.UTF_8);c.disconnect();if(code<200||code>=300)throw new Exception("Ошибка сервера ("+code+"). Проверьте подключение и доступ Firebase.");if(response.isEmpty()||"null".equals(response))return null;return new JSONObject(response);}
    private String message(Exception e){String m=e.getMessage();if(m==null)return "Не удалось выполнить вход.";if(m.contains("INVALID_PASSWORD")||m.contains("EMAIL_NOT_FOUND")||m.contains("INVALID_LOGIN_CREDENTIALS"))return "Неверная почта или пароль.";if(m.contains("TOO_MANY_ATTEMPTS"))return "Слишком много попыток. Попробуйте позже.";return m;}
    @Override public void onBackPressed(){if(!"Главная".equals(page)&&!idToken.isEmpty()){page="Главная";renderNav();renderPage();}else super.onBackPressed();}
    @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}