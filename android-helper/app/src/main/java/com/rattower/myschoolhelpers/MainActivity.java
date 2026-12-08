package com.rattower.myschoolhelpers;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.Intent;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final String API_KEY="AIzaSyCgg94UKKmOVaI49N3eo5rdJ8hbicAw69A";
    private static final String DB="https://myschool-871fe-default-rtdb.firebaseio.com/";
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private String idToken="",uid="",displayName="",role="",page="Главная",journalMode="Поведение",subject="Алгебра",journalMonth=new SimpleDateFormat("yyyy-MM",Locale.US).format(new Date());
    private JSONObject profile=new JSONObject(),grades=new JSONObject(),students=new JSONObject(),requests=new JSONObject(),history=new JSONObject(),events=new JSONObject(),documents=new JSONObject(),schedule=new JSONObject();
    private LinearLayout root,content,nav,header;
    private final ArrayList<HorizontalScrollView> journalScrolls=new ArrayList<>();
    private boolean syncingJournalScroll=false;
    private TextView pageTitle,pageSub,status;
    private final int blue=Color.rgb(43,112,198),ink=Color.rgb(37,51,73),muted=Color.rgb(111,126,146),bgColor=Color.rgb(243,246,250);
    private final String[] subjects={"Русский язык","Литература","Математика","Алгебра","Геометрия","История","Обществознание","География","Биология","Физика","Химия","Английский язык","Информатика","Физическая культура","Технология","Общее"};
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(Color.WHITE);getWindow().setNavigationBarColor(Color.WHITE);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);showLogin();}
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void pad(View v,int n){v.setPadding(dp(n),dp(n),dp(n),dp(n));}
    private Button btn(String s){Button b=new Button(this);b.setText(s);b.setTextSize(13);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackground(shape(blue,10));return b;}
    private Button soft(String s){Button b=btn(s);b.setTextColor(blue);b.setBackground(shape(Color.rgb(231,240,251),10));return b;}
    private EditText edit(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(14);e.setHint(hint);e.setPadding(dp(12),0,dp(12),0);e.setBackground(shape(Color.rgb(247,249,252),9));return e;}
    private void gap(LinearLayout p,int h){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private boolean allowed(){return "teacher".equals(role)||"assistant".equals(role)||"deputy".equals(role)||"admin".equals(role);}
    private String roleName(){switch(role){case "teacher":return "Учитель";case "assistant":return "Помощник";case "deputy":return "Заместитель";case "admin":return "Администратор";default:return "Нет доступа";}}
    private void showLogin(){
        LinearLayout wrap=col();wrap.setGravity(Gravity.CENTER_HORIZONTAL);wrap.setBackgroundColor(bgColor);wrap.setPadding(dp(24),dp(48),dp(24),dp(24));
        TextView logo=txt("mySCHOOL",29,blue,true);logo.setGravity(Gravity.CENTER);wrap.addView(logo);TextView cap=txt("РАБОЧЕЕ ПРОСТРАНСТВО СОТРУДНИКОВ",10,muted,true);cap.setGravity(Gravity.CENTER);wrap.addView(cap);
        LinearLayout card=col();card.setBackground(shape(Color.WHITE,18));card.setElevation(dp(3));card.setPadding(dp(20),dp(20),dp(20),dp(20));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(35);wrap.addView(card,cp);
        card.addView(txt("Вход в приложение",22,ink,true));gap(card,6);card.addView(txt("Только для учителей и помощников",13,muted,false));
        EditText email=edit("Электронная почта"),pass=edit("Пароль");pass.setInputType(129);addInput(card,"Электронная почта",email);addInput(card,"Пароль",pass);
        Button login=btn("Войти");LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(49));bp.topMargin=dp(18);card.addView(login,bp);TextView err=txt("",12,Color.RED,false);card.addView(err);
        TextView note=txt("Используйте тот же аккаунт, что и на сайте mySCHOOL. Роль назначается администратором в основном портале.",12,muted,false);note.setGravity(Gravity.CENTER);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2);np.topMargin=dp(22);wrap.addView(note,np);
        login.setOnClickListener(v->{String e=email.getText().toString().trim(),p=pass.getText().toString();if(e.isEmpty()||p.isEmpty()){err.setText("Введите почту и пароль.");return;}login.setEnabled(false);login.setText("Входим…");io.execute(()->{try{JSONObject a=post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key="+API_KEY,new JSONObject().put("email",e).put("password",p).put("returnSecureToken",true));idToken=a.getString("idToken");uid=a.getString("localId");profile=get("users/"+uid+".json");if(profile==null)throw new Exception("Профиль не найден. Сначала войдите на сайте.");role=profile.optString("role","pending");displayName=profile.optString("displayName",e);if(!allowed())throw new Exception("Доступ закрыт. Ваша роль: "+role);loadDataSync();main.post(this::showApp);}catch(Exception ex){main.post(()->{err.setText(errorText(ex));login.setEnabled(true);login.setText("Войти");});}});});
        ScrollView sc=new ScrollView(this);sc.addView(wrap);setContentView(sc);
    }
    private void addInput(LinearLayout p,String label,EditText e){gap(p,14);p.addView(txt(label,12,ink,true));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.topMargin=dp(5);p.addView(e,lp);}
    private void loadDataSync()throws Exception{
        JSONObject x=get("grades.json");grades=x==null?new JSONObject():x;Iterator<String> gradeKeys=grades.keys();while(gradeKeys.hasNext()){String gradeId=gradeKeys.next();JSONObject grade=grades.optJSONObject(gradeId);if(grade!=null)grade.put("_id",gradeId);}x=get("students.json");students=x==null?new JSONObject():x;
        x=get("requests.json");requests=x==null?new JSONObject():x;x=get("history.json");history=x==null?new JSONObject():x;
        x=get("events.json");events=x==null?new JSONObject():x;x=get("documents.json");documents=x==null?new JSONObject():x;
        x=get("schedule/rows.json");schedule=x==null?new JSONObject():x;
    }
    private void refresh(){status.setText("Обновление…");io.execute(()->{try{loadDataSync();main.post(()->{status.setText("Данные обновлены");renderPage();});}catch(Exception e){main.post(()->{status.setText("Нет соединения");toast(errorText(e));});}});}
    private void showApp(){
        root=col();root.setBackgroundColor(bgColor);header=col();header.setBackgroundColor(Color.WHITE);header.setPadding(dp(17),dp(12),dp(17),dp(12));
        LinearLayout top=row();ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.ic_launcher);icon.setScaleType(ImageView.ScaleType.CENTER_CROP);top.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout brand=col();brand.setPadding(dp(10),0,0,0);brand.addView(txt("mySCHOOL",18,blue,true));brand.addView(txt("Панель сотрудников",11,muted,false));top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView reload=txt("↻",25,blue,true);reload.setPadding(dp(10),0,dp(10),0);reload.setOnClickListener(v->refresh());top.addView(reload);TextView logout=txt("Выйти",12,blue,true);logout.setOnClickListener(v->{idToken="";uid="";showLogin();});top.addView(logout);header.addView(top);
        pageTitle=txt("Главная",21,ink,true);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=dp(14);header.addView(pageTitle,tp);pageSub=txt(displayName+" · "+roleName(),11,muted,false);header.addView(pageSub);root.addView(header);
        ScrollView sc=new ScrollView(this);content=col();content.setPadding(dp(14),dp(14),dp(14),dp(20));sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        nav=row();nav.setBackgroundColor(Color.WHITE);nav.setPadding(dp(4),dp(5),dp(4),dp(5));root.addView(nav);setContentView(root);renderNav();renderPage();
    }
    private void renderNav(){nav.removeAllViews();String[] items={"Главная","Журнал","Ученики","Баллы","Ещё"};String[] icons={"⌂","▦","♙","◎","•••"};for(int i=0;i<items.length;i++){String it=items[i];LinearLayout cell=col();cell.setGravity(Gravity.CENTER);TextView a=txt(icons[i],19,it.equals(page)?blue:muted,true);a.setGravity(Gravity.CENTER);TextView b=txt(it,10,it.equals(page)?blue:muted,it.equals(page));b.setGravity(Gravity.CENTER);cell.addView(a);cell.addView(b);cell.setOnClickListener(v->{page=it;renderNav();renderPage();});nav.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}}
    private void card(String h,String body){LinearLayout c=col();c.setBackground(shape(Color.WHITE,14));c.setPadding(dp(14),dp(13),dp(14),dp(13));c.addView(txt(h,15,ink,true));TextView t=txt(body,12,muted,false);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(5);c.addView(t,p);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(10);content.addView(c,cp);}
    private void addAction(String label,Runnable action){Button b=soft(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(45));p.bottomMargin=dp(8);content.addView(b,p);b.setOnClickListener(v->action.run());}
    private int count(JSONObject o){return o==null?0:o.length();}
    private void renderPage(){
        if(content==null)return;content.removeAllViews();pageTitle.setText(page);pageSub.setText(displayName+" · "+roleName());
        switch(page){
            case "Главная": renderHome();break;
            case "Журнал": renderJournal();break;
            case "Баллы": renderPoints();break;
            case "Ученики": renderStudents();break;
            default: renderMore();break;
        }
    }
    private void renderHome(){
        content.addView(txt("Здравствуйте, "+displayName+"!",19,ink,true));gap(content,4);content.addView(txt("Рабочее пространство класса 7Б",13,muted,false));
        LinearLayout stats=row();stats.addView(stat("Ученики",String.valueOf(count(students))));stats.addView(stat("Записи журнала",String.valueOf(count(grades))));stats.addView(stat("Заявки",String.valueOf(count(requests))));content.addView(stats);
        addAction("Открыть электронный журнал",()->go("Журнал"));addAction("Посмотреть баллы класса",()->go("Баллы"));addAction("Добавить замечание / заявку",this::newRequest);
        card("Синхронизация","Приложение использует общую базу Firebase. Изменения, сохранённые здесь, доступны на сайте mySCHOOL после обновления.");
        card("События",eventSummary());
    }
    private View stat(String label,String value){LinearLayout c=col();c.setBackground(shape(Color.WHITE,12));c.setPadding(dp(10),dp(11),dp(8),dp(11));c.addView(txt(value,21,blue,true));c.addView(txt(label,10,muted,false));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(0,dp(10),dp(6),dp(12));c.setLayoutParams(p);return c;}
    private void go(String p){page=p;renderNav();renderPage();}
    private String eventSummary(){if(events.length()==0)return "Ближайших событий пока нет.";ArrayList<String>a=new ArrayList<>();Iterator<String>it=events.keys();while(it.hasNext()&&a.size()<4){JSONObject e=events.optJSONObject(it.next());if(e!=null)a.add(e.optString("date","")+" · "+e.optString("title","Событие"));}return android.text.TextUtils.join("\n",a);}
    private void renderJournal(){
        content.removeAllViews();
        LinearLayout banner=row();banner.setBackground(shape(Color.WHITE,12));banner.setPadding(dp(13),dp(13),dp(13),dp(13));
        TextView mark=txt("МШ",15,Color.WHITE,true);mark.setGravity(Gravity.CENTER);mark.setBackground(shape(Color.rgb(23,105,170),10));banner.addView(mark,new LinearLayout.LayoutParams(dp(46),dp(46)));
        LinearLayout title=col();title.setPadding(dp(11),0,0,0);title.addView(txt("ЭЛЕКТРОННЫЙ ЖУРНАЛ",10,muted,true));title.addView(txt("Журнал класса 7Б",18,ink,true));title.addView(txt("Кабинет сотрудников · учебный год 2026/2027",11,muted,false));banner.addView(title,new LinearLayout.LayoutParams(0,-2,1));content.addView(banner);gap(content,12);
        LinearLayout panel=col();panel.setBackground(shape(Color.WHITE,12));panel.setPadding(dp(0),dp(0),dp(0),dp(8));content.addView(panel);
        LinearLayout ph=row();ph.setPadding(dp(16),dp(15),dp(16),dp(12));ph.addView(txt("КЛАССНОЕ РУКОВОДСТВО",9,muted,true),new LinearLayout.LayoutParams(0,-2,1));ph.addView(txt("● Онлайн-обновление",10,Color.rgb(32,166,106),true));panel.addView(ph);
        LinearLayout tabs=row();tabs.setPadding(dp(10),0,dp(10),0);for(String mode:new String[]{"Поведение","Посещаемость"}){Button b=journalMode.equals(mode)?btn(mode.equals("Поведение")?"Поведение по предметам":"Посещаемость"):soft(mode.equals("Поведение")?"Поведение по предметам":"Посещаемость");LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(43),1);bp.setMargins(dp(3),0,dp(3),0);tabs.addView(b,bp);b.setOnClickListener(v->{journalMode=mode;renderPage();});}panel.addView(tabs);
        LinearLayout filters=col();filters.setPadding(dp(14),dp(13),dp(14),dp(10));panel.addView(filters);
        if("Поведение".equals(journalMode)){filters.addView(txt("Учебный предмет",11,muted,true));Spinner subjectPick=new Spinner(this);subjectPick.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,subjects));subjectPick.setSelection(Math.max(0,Arrays.asList(subjects).indexOf(subject)));filters.addView(subjectPick);subjectPick.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?>p){}public void onItemSelected(android.widget.AdapterView<?>p,View v,int pos,long id){if(!subject.equals(subjects[pos])){subject=subjects[pos];renderPage();}}});}
        gap(filters,6);filters.addView(txt("Месяц журнала (ГГГГ-ММ)",11,muted,true));EditText month=edit("2026-12");month.setText(journalMonth);filters.addView(month,new LinearLayout.LayoutParams(-1,dp(43)));month.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence x,int st,int c,int a){}public void onTextChanged(CharSequence x,int st,int before,int count){if(x.length()==7&&x.toString().matches("\\d{4}-\\d{2}")){journalMonth=x.toString();renderJournalTable(panel);}}public void afterTextChanged(android.text.Editable e){}});
        gap(filters,6);filters.addView(txt("Найти ученика",11,muted,true));EditText search=edit("Введите фамилию или имя");filters.addView(search,new LinearLayout.LayoutParams(-1,dp(43)));
        LinearLayout summary=row();summary.setBackgroundColor(Color.rgb(249,251,254));summary.setPadding(dp(14),dp(12),dp(14),dp(12));summary.addView(txt("Класс 7Б",11,ink,true),new LinearLayout.LayoutParams(0,-2,1));summary.addView(txt("Учеников: "+count(students),11,muted,false));panel.addView(summary);
        TextView note=txt("Поведение: выберите предмет и нажмите на ячейку нужной даты. Посещаемость: Н — отсутствовал, Б — болел, У — уважительная причина.",11,muted,false);note.setPadding(dp(14),dp(12),dp(14),dp(12));panel.addView(note);
        LinearLayout tableHost=col();panel.addView(tableHost);search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence x,int st,int c,int a){}public void onTextChanged(CharSequence x,int st,int before,int count){buildJournalMatrix(tableHost,x.toString());}public void afterTextChanged(android.text.Editable e){}});
        buildJournalMatrix(tableHost,"");
        LinearLayout legend=row();legend.setPadding(dp(14),dp(12),dp(14),dp(6));legend.setGravity(Gravity.CENTER_VERTICAL);
        for(String v:new String[]{"5","4","3","2","Н","Б","У"}){TextView chip=txt(v,11,("2".equals(v)?Color.rgb(180,60,53):("Н".equals(v)||"Б".equals(v)||"У".equals(v)?Color.rgb(138,91,22):blue)),true);chip.setGravity(Gravity.CENTER);chip.setBackground(shape(Color.rgb(241,246,251),6));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(29),dp(27));lp.setMargins(0,0,dp(6),0);legend.addView(chip,lp);}panel.addView(legend);
    }
    private void renderJournalTable(LinearLayout panel){renderPage();}
    private void buildJournalMatrix(LinearLayout host,String query){
        host.removeAllViews();journalScrolls.clear();
        if(!journalMonth.matches("\\d{4}-\\d{2}")){host.addView(txt("Укажите месяц в формате ГГГГ-ММ",12,muted,false));return;}
        int year=Integer.parseInt(journalMonth.substring(0,4)),month=Integer.parseInt(journalMonth.substring(5,7));if(month<1||month>12){host.addView(txt("Некорректный месяц",12,muted,false));return;}
        ArrayList<String> dates=new ArrayList<>();Calendar cal=new GregorianCalendar(year,month-1,1);int days=cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        for(int d=1;d<=days;d++){cal.set(Calendar.DAY_OF_MONTH,d);int dow=cal.get(Calendar.DAY_OF_WEEK);if(dow!=Calendar.SUNDAY&&dow!=Calendar.SATURDAY)dates.add(String.format(Locale.US,"%04d-%02d-%02d",year,month,d));}
        ArrayList<String> ids=new ArrayList<>();Iterator<String> it=students.keys();while(it.hasNext()){String id=it.next();if(name(id).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))ids.add(id);}Collections.sort(ids,(a,b)->name(a).compareToIgnoreCase(name(b)));
        if(ids.isEmpty()){TextView empty=txt("Список учащихся пока пуст или ничего не найдено.",12,muted,false);empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(28),0,dp(28));host.addView(empty);return;}
        int nameWidth=190,cellWidth=48;
        LinearLayout headerRow=row();TextView nameHead=txt("Список учащихся",11,ink,true);nameHead.setGravity(Gravity.CENTER_VERTICAL);nameHead.setPadding(dp(12),0,dp(8),0);nameHead.setBackgroundColor(Color.rgb(245,248,252));headerRow.addView(nameHead,new LinearLayout.LayoutParams(dp(nameWidth),dp(53)));
        HorizontalScrollView headerScroll=new HorizontalScrollView(this);headerScroll.setHorizontalScrollBarEnabled(false);headerScroll.setFillViewport(false);LinearLayout dateHeaders=row();dateHeaders.setBackgroundColor(Color.rgb(245,248,252));
        for(String date:dates){LinearLayout h=col();h.setGravity(Gravity.CENTER);String day=date.substring(8);Calendar c=Calendar.getInstance();try{c.setTime(new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(date));}catch(Exception ignored){}h.addView(txt(String.valueOf(Integer.parseInt(day)),12,ink,true));h.addView(txt(new SimpleDateFormat("EE",new Locale("ru")).format(c.getTime()).toUpperCase(new Locale("ru")),8,muted,false));dateHeaders.addView(h,new LinearLayout.LayoutParams(dp(cellWidth),dp(53)));}headerScroll.addView(dateHeaders);headerRow.addView(headerScroll,new LinearLayout.LayoutParams(0,dp(53),1));host.addView(headerRow);journalScrolls.add(headerScroll);headerScroll.setOnScrollChangeListener((View v,int x,int y,int ox,int oy)->syncJournalScrolls((HorizontalScrollView)v,x));
        String kind="Посещаемость".equals(journalMode)?"attendance":"behavior";
        for(String id:ids){LinearLayout line=row();TextView student=txt(name(id),12,ink,true);student.setGravity(Gravity.CENTER_VERTICAL);student.setPadding(dp(12),0,dp(7),0);student.setBackgroundColor(Color.WHITE);line.addView(student,new LinearLayout.LayoutParams(dp(nameWidth),dp(43)));
            HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);hs.setFillViewport(false);LinearLayout cells=row();for(String date:dates){JSONObject entry=findJournalEntry(id,date,kind);JSONObject attendance="behavior".equals(kind)?findJournalEntry(id,date,"attendance"):null;String value=attendance!=null?attendance.optString("value"):entry==null?"":entry.optString("value");boolean isAttendance=attendance!=null||"attendance".equals(kind);TextView cell=txt(value.isEmpty()?"＋":value,13,markColor(value),true);cell.setGravity(Gravity.CENTER);cell.setPadding(dp(2),dp(2),dp(2),dp(2));cell.setBackground(shape(markBackground(value),7));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(cellWidth),dp(42));cells.addView(cell,cp);cell.setOnClickListener(v->{if(isAttendance&&"Поведение".equals(journalMode)){journalMode="Посещаемость";renderPage();markDialog(id,null,date);}else markDialog(id,entry,date);});}hs.addView(cells);line.addView(hs,new LinearLayout.LayoutParams(0,dp(43),1));host.addView(line);journalScrolls.add(hs);hs.setOnScrollChangeListener((View v,int x,int y,int ox,int oy)->syncJournalScrolls((HorizontalScrollView)v,x));View sep=new View(this);sep.setBackgroundColor(Color.rgb(233,237,243));host.addView(sep,new LinearLayout.LayoutParams(-1,dp(1)));}
    }
    private void syncJournalScrolls(HorizontalScrollView source,int x){if(syncingJournalScroll)return;syncingJournalScroll=true;for(HorizontalScrollView h:journalScrolls)if(h!=source&&h.getScrollX()!=x)h.scrollTo(x,0);syncingJournalScroll=false;}
    private JSONObject findJournalEntry(String studentId,String date,String kind){JSONObject found=null;Iterator<String>it=grades.keys();while(it.hasNext()){JSONObject g=grades.optJSONObject(it.next());if(g==null||!studentId.equals(g.optString("studentId"))||!date.equals(g.optString("date")))continue;String k=g.optString("kind","behavior");if("behavior".equals(kind)?(k.equals("behavior")||k.isEmpty())&&subject.equals(g.optString("subject","Общее")):k.equals(kind)){if(found==null||g.optLong("createdAt")>found.optLong("createdAt"))found=g;}}return found;}
    private int markColor(String v){if("2".equals(v))return Color.rgb(180,60,53);if("3".equals(v))return Color.rgb(149,96,11);if("4".equals(v)||"5".equals(v))return Color.rgb(40,122,67);if("Н".equals(v)||"Б".equals(v)||"У".equals(v))return Color.rgb(138,91,22);if("О".equals(v))return Color.rgb(168,105,14);return blue;}
    private int markBackground(String v){if("2".equals(v))return Color.rgb(255,240,238);if("3".equals(v))return Color.rgb(255,246,229);if("4".equals(v)||"5".equals(v))return Color.rgb(237,247,239);if("Н".equals(v)||"Б".equals(v)||"У".equals(v)||"О".equals(v))return Color.rgb(255,247,231);return Color.rgb(242,246,251);}
    private void chooseStudentAndMark(){
        ArrayList<String> names=new ArrayList<>(),ids=new ArrayList<>();Iterator<String> it=students.keys();while(it.hasNext()){String id=it.next();JSONObject st=students.optJSONObject(id);if(st!=null){ids.add(id);names.add(st.optString("name",st.optString("fullName","Ученик")));}}
        if(ids.isEmpty()){toast("Список учеников пуст");return;}new AlertDialog.Builder(this).setTitle("Выберите ученика").setItems(names.toArray(new String[0]),(d,w)->markDialog(ids.get(w),null)).show();
    }
    private void markDialog(String studentId,JSONObject existing){markDialog(studentId,existing,null);}
    private void markDialog(String studentId,JSONObject existing,String selectedDate){
        JSONObject st=students.optJSONObject(studentId);
        String student=st==null?"Ученик":st.optString("name",st.optString("fullName","Ученик"));
        boolean attendance="Посещаемость".equals(journalMode);
        String[] marks=attendance?new String[]{"Н","Б","У"}:new String[]{"2","3","4","5","О","Н","Б","У"};
        String initialDate=existing!=null?existing.optString("date",""):selectedDate!=null?selectedDate:new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());

        LinearLayout box=col();
        box.setPadding(dp(18),dp(8),dp(18),dp(4));
        box.setBackgroundColor(Color.WHITE);

        LinearLayout studentCard=col();
        studentCard.setPadding(dp(14),dp(13),dp(14),dp(13));
        studentCard.setBackground(shape(Color.rgb(242,247,253),14));
        studentCard.addView(txt(attendance?"ПОСЕЩАЕМОСТЬ":"ЭЛЕКТРОННЫЙ ЖУРНАЛ",10,blue,true));
        TextView studentTitle=txt(student,19,ink,true);
        LinearLayout.LayoutParams stp=new LinearLayout.LayoutParams(-1,-2);stp.topMargin=dp(4);studentCard.addView(studentTitle,stp);
        TextView studentHint=txt(attendance?"Отметьте статус присутствия":"Выберите оценку или отметку поведения",12,muted,false);
        LinearLayout.LayoutParams shp=new LinearLayout.LayoutParams(-1,-2);shp.topMargin=dp(3);studentCard.addView(studentHint,shp);
        box.addView(studentCard);

        gap(box,14);
        box.addView(txt("ДАТА ЗАПИСИ",10,muted,true));
        EditText date=edit("ГГГГ-ММ-ДД");date.setText(initialDate);
        LinearLayout.LayoutParams dateLp=new LinearLayout.LayoutParams(-1,dp(47));dateLp.topMargin=dp(6);box.addView(date,dateLp);

        Spinner sub=new Spinner(this);
        sub.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,subjects));
        String selectedSubject=existing==null?subject:existing.optString("subject","Общее");
        sub.setSelection(Math.max(0,Arrays.asList(subjects).indexOf(selectedSubject)));
        if(!attendance){
            gap(box,13);box.addView(txt("ПРЕДМЕТ",10,muted,true));
            LinearLayout.LayoutParams subLp=new LinearLayout.LayoutParams(-1,dp(46));subLp.topMargin=dp(3);box.addView(sub,subLp);
        }

        gap(box,13);
        box.addView(txt(attendance?"СТАТУС":"ОЦЕНКА ИЛИ ОТМЕТКА",10,muted,true));
        String initialMark=existing==null?marks[0]:existing.optString("value",marks[0]);
        final String[] chosen={Arrays.asList(marks).contains(initialMark)?initialMark:marks[0]};
        LinearLayout choices=col();
        int perRow=marks.length==7?4:3;
        for(int i=0;i<marks.length;i+=perRow){
            LinearLayout line=row();
            for(int j=i;j<Math.min(i+perRow,marks.length);j++){
                final String value=marks[j];
                TextView chip=txt(value,17,markColor(value),true);
                chip.setGravity(Gravity.CENTER);
                chip.setBackground(shape(value.equals(chosen[0])?markBackground(value):Color.rgb(246,248,251),11));
                LinearLayout.LayoutParams chipLp=new LinearLayout.LayoutParams(0,dp(48),1);
                chipLp.setMargins(0,0,dp(7),dp(7));line.addView(chip,chipLp);
                chip.setOnClickListener(v->{chosen[0]=value;for(int k=0;k<choices.getChildCount();k++){LinearLayout rr=(LinearLayout)choices.getChildAt(k);for(int z=0;z<rr.getChildCount();z++){TextView c=(TextView)rr.getChildAt(z);String val=c.getText().toString();c.setBackground(shape(val.equals(chosen[0])?markBackground(val):Color.rgb(246,248,251),11));c.setTextColor(markColor(val));}}});
            }
            choices.addView(line);
        }
        box.addView(choices);
        EditText lateMinutes=edit("Например, 10");lateMinutes.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        LinearLayout lateBox=col();lateBox.setBackground(shape(Color.rgb(255,247,231),10));lateBox.setPadding(dp(12),dp(9),dp(12),dp(9));lateBox.addView(txt("На сколько минут опоздал?",11,ink,true));lateBox.addView(lateMinutes,new LinearLayout.LayoutParams(-1,dp(43)));
        if(existing!=null&&"О".equals(existing.optString("value")))lateMinutes.setText(String.valueOf(existing.optInt("lateMinutes",0)));
        lateBox.setVisibility(existing!=null&&"О".equals(existing.optString("value"))?View.VISIBLE:View.GONE);
        LinearLayout.LayoutParams lateLp=new LinearLayout.LayoutParams(-1,-2);lateLp.topMargin=dp(5);box.addView(lateBox,lateLp);
        for(int k=0;k<choices.getChildCount();k++){LinearLayout rr=(LinearLayout)choices.getChildAt(k);for(int z=0;z<rr.getChildCount();z++){TextView chip=(TextView)rr.getChildAt(z);chip.setOnClickListener(v->{chosen[0]=chip.getText().toString();lateBox.setVisibility("О".equals(chosen[0])?View.VISIBLE:View.GONE);for(int q=0;q<choices.getChildCount();q++){LinearLayout row=(LinearLayout)choices.getChildAt(q);for(int w=0;w<row.getChildCount();w++){TextView c=(TextView)row.getChildAt(w);String val=c.getText().toString();c.setBackground(shape(val.equals(chosen[0])?markBackground(val):Color.rgb(246,248,251),11));c.setTextColor(markColor(val));}}});}}

        gap(box,6);
        box.addView(txt("КОММЕНТАРИЙ",10,muted,true));
        EditText comment=edit("Добавить комментарий или замечание");
        comment.setSingleLine(false);comment.setMinLines(2);comment.setGravity(Gravity.TOP|Gravity.START);
        comment.setPadding(dp(12),dp(10),dp(12),dp(10));
        if(existing!=null)comment.setText(existing.optString("comment",""));
        LinearLayout.LayoutParams commentLp=new LinearLayout.LayoutParams(-1,dp(76));commentLp.topMargin=dp(6);box.addView(comment,commentLp);

        AlertDialog.Builder dialogBuilder=new AlertDialog.Builder(this)
            .setTitle(existing==null?"Новая запись":"Изменение записи")
            .setView(box)
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Сохранить",null);
        if(existing!=null)dialogBuilder.setNeutralButton("Удалить запись",null);
        AlertDialog dialog=dialogBuilder.create();
        dialog.show();
        dialog.getWindow().setBackgroundDrawable(shape(Color.WHITE,18));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(blue);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(muted);
        if(existing!=null){
            Button remove=dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            remove.setTextColor(Color.rgb(205,55,65));
            remove.setOnClickListener(v->new AlertDialog.Builder(this)
                .setTitle("Удалить запись?")
                .setMessage("Запись будет удалена из общего журнала сайта и приложения.")
                .setNegativeButton("Отмена",null)
                .setPositiveButton("Удалить",(confirm,which)->{
                    dialog.dismiss();
                    deleteMark(existing);
                }).show());
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String dt=date.getText().toString().trim();
            if(!dt.matches("\\d{4}-\\d{2}-\\d{2}")){date.setError("Формат: ГГГГ-ММ-ДД");return;}
            String val=chosen[0],subj=attendance?"":subjects[sub.getSelectedItemPosition()];
            if("О".equals(val)){String mins=lateMinutes.getText().toString().trim();if(mins.isEmpty()||Integer.parseInt(mins)<1||Integer.parseInt(mins)>300){lateMinutes.setError("Укажите от 1 до 300 минут");return;}}
            JSONObject payload=new JSONObject();
            try{
                payload.put("studentId",studentId);payload.put("studentName",student);
                payload.put("date",dt);payload.put("value",val);
                if("О".equals(val))payload.put("lateMinutes",Integer.parseInt(lateMinutes.getText().toString().trim()));
                payload.put("comment",comment.getText().toString().trim());
                payload.put("kind",attendance?"attendance":"behavior");
                if(!attendance)payload.put("subject",subj);
                payload.put("createdAt",System.currentTimeMillis());
                payload.put("createdBy",uid);payload.put("createdByName",displayName);
            }catch(Exception ignored){}
            dialog.dismiss();
            saveMark(existing==null?null:existing.optString("_id",null),payload);
        });
    }
    private void saveMark(String id,JSONObject data){io.execute(()->{try{if(id==null)post(DB+"grades.json?auth="+enc(idToken),data);else patch("grades/"+id+".json",data);loadDataSync();main.post(()->{toast("Запись сохранена и синхронизирована");renderPage();});}catch(Exception e){main.post(()->toast(errorText(e)));}});}
    private void editMark(JSONObject g){String sid=g.optString("studentId","");journalMode="attendance".equals(g.optString("kind"))?"Посещаемость":"Поведение";markDialog(sid,g);}
    private void deleteMark(JSONObject g){String recordId=g==null?"":g.optString("_id","");if(recordId.trim().isEmpty()){toast("Не удалось определить ID записи. Удаление отменено, журнал не затронут.");return;}new AlertDialog.Builder(this).setTitle("Удалить запись?").setMessage("Она исчезнет из общего журнала сайта и приложения.").setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,w)->io.execute(()->{try{delete("grades/"+recordId+".json");loadDataSync();main.post(()->{toast("Запись удалена");renderPage();});}catch(Exception e){main.post(()->toast(errorText(e)));}})).show();}
    private void renderStudents(){
        content.addView(txt("Ученики класса 7Б",18,ink,true));
        ArrayList<String> ids=new ArrayList<>();Iterator<String> it=students.keys();while(it.hasNext())ids.add(it.next());Collections.sort(ids,(a,b)->name(a).compareToIgnoreCase(name(b)));
        if(ids.isEmpty()){card("Список пуст","Ученики появятся здесь после загрузки данных.");return;}
        for(String id:ids){JSONObject st=students.optJSONObject(id);String details=st==null?"":st.optString("class","");card(name(id),"Баллы: "+(st==null?100:st.optInt("score",100))+"/100"+(details.isEmpty()?"":" · "+details));}
    }
    private void renderPoints(){
        content.addView(txt("Баллы класса",18,ink,true));double sum=0;int n=0;Iterator<String>it=students.keys();while(it.hasNext()){JSONObject s=students.optJSONObject(it.next());if(s!=null){sum+=s.optDouble("score",100);n++;}}
        card("Средний балл класса",n==0?"—":Math.round(sum/n)+" / 100");addAction("+ Замечание или заявка",this::newRequest);
        ArrayList<String> keys=new ArrayList<>();it=students.keys();while(it.hasNext())keys.add(it.next());Collections.sort(keys,(a,b)->name(a).compareToIgnoreCase(name(b)));
        for(String id:keys){JSONObject s=students.optJSONObject(id);int score=s==null?100:s.optInt("score",100);card(name(id),score+" / 100 баллов · "+(score>=80?"Хороший уровень":score>=50?"Требует внимания":"Низкий показатель"));}
        gap(content,5);content.addView(txt("Заявки и замечания",15,ink,true));ArrayList<String> rkeys=new ArrayList<>();it=requests.keys();while(it.hasNext())rkeys.add(it.next());Collections.sort(rkeys,(a,b)->Long.compare(requests.optJSONObject(b)==null?0:requests.optJSONObject(b).optLong("at"),requests.optJSONObject(a)==null?0:requests.optJSONObject(a).optLong("at")));
        for(String id:rkeys){JSONObject r=requests.optJSONObject(id);if(r==null)continue;String summary=r.optString("studentName","Ученик")+" · "+r.optString("category","Заявка")+"\n"+r.optString("reason","")+"\n"+r.optString("status","pending")+" · "+r.optInt("delta",0)+" баллов";card(summary,"Автор: "+r.optString("createdByName","Пользователь"));if("admin".equals(role)&&"pending".equals(r.optString("status"))){LinearLayout actions=row();Button yes=btn("Подтвердить"),no=soft("Отклонить");actions.addView(yes);actions.addView(no);content.addView(actions);yes.setOnClickListener(v->decideRequest(id,true));no.setOnClickListener(v->decideRequest(id,false));}}
    }
    private String name(String id){JSONObject s=students.optJSONObject(id);return s==null?"Ученик":s.optString("name",s.optString("fullName","Ученик"));}
    private void newRequest(){
        ArrayList<String> names=new ArrayList<>(),ids=new ArrayList<>();Iterator<String>it=students.keys();while(it.hasNext()){String id=it.next();ids.add(id);names.add(name(id));}if(ids.isEmpty()){toast("Нет учеников");return;}
        LinearLayout box=col();box.setPadding(dp(16),dp(5),dp(16),0);Spinner who=new Spinner(this);who.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));box.addView(txt("Ученик",12,muted,true));box.addView(who);
        Spinner cat=new Spinner(this);String[] cats={"Классное поручение","Нарушение договорённости класса","Положительный вклад в жизнь класса","Замечание","Другое"};cat.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,cats));gap(box,8);box.addView(txt("Категория",12,muted,true));box.addView(cat);
        Spinner delta=new Spinner(this);String[] ds={"−2 балла","−5 баллов","−10 баллов","+2 балла","+5 баллов","Без изменения"};int[] vals={-2,-5,-10,2,5,0};delta.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,ds));gap(box,8);box.addView(txt("Предлагаемое изменение баллов",12,muted,true));box.addView(delta);
        EditText reason=edit("Кратко опишите ситуацию по фактам");reason.setSingleLine(false);reason.setMinLines(3);gap(box,8);box.addView(reason);
        new AlertDialog.Builder(this).setTitle("Новое замечание / заявка").setView(box).setNegativeButton("Отмена",null).setPositiveButton("Отправить",(d,w)->{String text=reason.getText().toString().trim();if(text.isEmpty()){toast("Добавьте описание");return;}JSONObject payload=new JSONObject();try{payload.put("studentId",ids.get(who.getSelectedItemPosition()));payload.put("studentName",names.get(who.getSelectedItemPosition()));payload.put("category",cats[cat.getSelectedItemPosition()]);payload.put("delta",vals[delta.getSelectedItemPosition()]);payload.put("reason",text);payload.put("createdBy",uid);payload.put("createdByName",displayName);payload.put("status","pending");payload.put("at",System.currentTimeMillis());}catch(Exception ignored){}io.execute(()->{try{post(DB+"requests.json?auth="+enc(idToken),payload);loadDataSync();main.post(()->{toast("Заявка отправлена");renderPage();});}catch(Exception e){main.post(()->toast(errorText(e)));}});}).show();
    }
    private void decideRequest(String id,boolean approve){io.execute(()->{try{JSONObject r=requests.optJSONObject(id);if(r==null)throw new Exception("Заявка не найдена");JSONObject changes=new JSONObject();changes.put("status",approve?"approved":"rejected");changes.put("reviewedAt",System.currentTimeMillis());changes.put("reviewedBy",uid);patch("requests/"+id+".json",changes);if(approve){String sid=r.optString("studentId");JSONObject st=students.optJSONObject(sid);if(st!=null){int old=st.optInt("score",100),next=Math.max(0,Math.min(100,old+r.optInt("delta")));patch("students/"+sid+".json",new JSONObject().put("score",next));JSONObject h=new JSONObject().put("studentId",sid).put("studentName",name(sid)).put("reason",r.optString("category")+": "+r.optString("reason")).put("delta",next-old).put("score",next).put("requestId",id).put("at",System.currentTimeMillis()).put("approvedBy",uid);post(DB+"history.json?auth="+enc(idToken),h);}}loadDataSync();main.post(()->{toast(approve?"Заявка подтверждена":"Заявка отклонена");renderPage();});}catch(Exception e){main.post(()->toast(errorText(e)));}});}
    private static final String[] scheduleDays={"Понедельник","Вторник","Среда","Четверг","Пятница"};
    private JSONArray scheduleRowsArray(){
        try{return new JSONArray(schedule.optString("value","[]"));}catch(Exception e){return new JSONArray();}
    }
    private void renderScheduleScreen(){
        content.removeAllViews();content.addView(txt("Расписание класса",18,ink,true));
        JSONArray rows=scheduleRowsArray();
        if(rows.length()==0){card("Расписание пока не заполнено","Добавьте уроки в режиме администратора или проверьте данные на сайте.");}
        for(int i=0;i<rows.length();i++){
            JSONObject lesson=rows.optJSONObject(i);if(lesson==null)continue;
            JSONArray subjectsForDay=lesson.optJSONArray("lessons");StringBuilder details=new StringBuilder();
            for(int d=0;d<scheduleDays.length;d++){String val=subjectsForDay==null?"":subjectsForDay.optString(d,"");if(!val.isEmpty())details.append(scheduleDays[d]).append(": ").append(val).append("\n");}
            card("Урок "+(i+1)+" · "+lesson.optString("time",""),details.length()==0?"Предметы не указаны":details.toString().trim());
        }
        if("admin".equals(role)){
            gap(content,8);addAction("＋ Добавить урок",()->{try{rows.put(new JSONObject().put("time","").put("lessons",new JSONArray()));renderScheduleScreen();}catch(Exception ignored){}});
            for(int i=0;i<rows.length();i++){
                final int index=i;JSONObject lesson=rows.optJSONObject(i);if(lesson==null)continue;
                LinearLayout editor=col();editor.setBackground(shape(Color.WHITE,12));editor.setPadding(dp(12),dp(10),dp(12),dp(10));
                editor.addView(txt("Редактирование урока "+(i+1),13,ink,true));
                EditText time=edit("Время, например 08:30–09:15");time.setText(lesson.optString("time",""));editor.addView(time,new LinearLayout.LayoutParams(-1,dp(43)));
                JSONArray dayValues=lesson.optJSONArray("lessons");EditText[] fields=new EditText[5];
                for(int d=0;d<5;d++){fields[d]=edit(scheduleDays[d]);fields[d].setText(dayValues==null?"":dayValues.optString(d,""));editor.addView(fields[d],new LinearLayout.LayoutParams(-1,dp(43)));}
                Button save=btn("Сохранить урок");Button remove=soft("Удалить урок");LinearLayout actions=row();actions.addView(save,new LinearLayout.LayoutParams(0,dp(44),1));actions.addView(remove,new LinearLayout.LayoutParams(0,dp(44),1));editor.addView(actions);
                save.setOnClickListener(v->{try{JSONObject updated=new JSONObject();JSONArray lessons=new JSONArray();for(EditText field:fields)lessons.put(field.getText().toString().trim());updated.put("time",time.getText().toString().trim());updated.put("lessons",lessons);rows.put(index,updated);saveScheduleRows(rows);}catch(Exception e){toast("Не удалось подготовить расписание");}});
                remove.setOnClickListener(v->{JSONArray next=new JSONArray();for(int j=0;j<rows.length();j++)if(j!=index)next.put(rows.opt(j));saveScheduleRows(next);});
                LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,-2);ep.bottomMargin=dp(10);content.addView(editor,ep);
            }
            addAction("Сохранить всё расписание",()->saveScheduleRows(rows));
        }else card("Редактирование","Изменять расписание может главный староста.");
    }
    private void saveScheduleRows(JSONArray rows){
        io.execute(()->{try{request(DB+"schedule/rows.json?auth="+enc(idToken),"PUT",new JSONObject().put("rows",rows));loadDataSync();main.post(()->{toast("Расписание сохранено и синхронизировано");renderScheduleScreen();});}catch(Exception e){main.post(()->toast(errorText(e)));}});
    }
    private void renderMore(){
        content.addView(txt("Дополнительные разделы",18,ink,true));addAction("Список учеников",()->{content.removeAllViews();content.addView(txt("Ученики класса",18,ink,true));Iterator<String>it=students.keys();while(it.hasNext()){String id=it.next();card(name(id),"Баллы: "+(students.optJSONObject(id)==null?100:students.optJSONObject(id).optInt("score",100))+"/100");}});
        addAction("Расписание",this::renderScheduleScreen);
        addAction("События класса",()->{content.removeAllViews();content.addView(txt("События",18,ink,true));card("Календарь",eventSummary());});
        addAction("Документы",()->{content.removeAllViews();content.addView(txt("Документы класса",18,ink,true));if(documents.length()==0)card("Документов пока нет","Файлы, добавленные на сайте, появятся здесь.");Iterator<String>it=documents.keys();while(it.hasNext()){JSONObject d=documents.optJSONObject(it.next());if(d==null)continue;Button b=soft("Открыть: "+d.optString("title",d.optString("fileName","Документ")));content.addView(b);String url=d.optString("url","");b.setOnClickListener(v->{if(!url.isEmpty())try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("Не удалось открыть документ");}});}});
        addAction("Профиль",()->{content.removeAllViews();content.addView(txt("Профиль",18,ink,true));card(displayName,roleName());card("Учётная запись","UID: "+uid);addAction("Выйти из аккаунта",()->{idToken="";uid="";showLogin();});});
        addAction("Обновить данные",this::refresh);
    }
    private String enc(String s){try{return URLEncoder.encode(s,"UTF-8");}catch(Exception e){return s;}}
    private JSONObject post(String url,JSONObject data)throws Exception{return request(url,"POST",data);}
    private JSONObject get(String path)throws Exception{return request(DB+path+"?auth="+enc(idToken),"GET",null);}
    private JSONObject patch(String path,JSONObject data)throws Exception{return request(DB+path+"?auth="+enc(idToken),"PATCH",data);}
    private JSONObject delete(String path)throws Exception{return request(DB+path+"?auth="+enc(idToken),"DELETE",null);}
    private JSONObject request(String url,String method,JSONObject data)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(20000);if(data!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");try(OutputStream o=c.getOutputStream()){o.write(data.toString().getBytes(StandardCharsets.UTF_8));}}
        int code=c.getResponseCode();InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[]buf=new byte[4096];int n;while(in!=null&&(n=in.read(buf))!=-1)out.write(buf,0,n);String response=new String(out.toByteArray(),StandardCharsets.UTF_8);c.disconnect();if(code<200||code>=300)throw new Exception("Firebase вернул ошибку "+code+": "+response);if(response.isEmpty()||"null".equals(response))return null;try{return new JSONObject(response);}catch(Exception e){return new JSONObject().put("value",response);}
    }
    private String errorText(Exception e){String m=e.getMessage()==null?"Ошибка":e.getMessage();if(m.contains("INVALID_PASSWORD")||m.contains("EMAIL_NOT_FOUND")||m.contains("INVALID_LOGIN_CREDENTIALS"))return "Неверная почта или пароль.";if(m.contains("PERMISSION_DENIED"))return "Firebase запретил операцию. Проверьте правила доступа.";if(m.contains("TOO_MANY_ATTEMPTS"))return "Слишком много попыток. Попробуйте позже.";return m;}
    @Override public void onBackPressed(){if(!"Главная".equals(page)&&!idToken.isEmpty())go("Главная");else super.onBackPressed();}
    @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}