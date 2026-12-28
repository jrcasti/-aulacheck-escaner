package cl.aulacheck.docente;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final int NAV=Color.rgb(17,47,64), TEAL=Color.rgb(14,119,124), INK=Color.rgb(20,52,70),
        MUTED=Color.rgb(80,108,122), BG=Color.rgb(240,245,247), WHITE=Color.WHITE, LIGHT=Color.rgb(226,244,241),
        BORDER=Color.rgb(216,230,235), DANGER=Color.rgb(155,42,43);
    static final String SCANNER="https://jrcasti.github.io/-aulacheck-escaner/";
    static final int CAMERA_CODE=41, EXPORT_CODE=42;
    final ExecutorService executor=Executors.newSingleThreadExecutor();
    String token="",screen="login",scannerSession="",pendingExport="";
    JSONObject home=new JSONObject(),curriculum=new JSONObject();
    LinearLayout root,content,nav;
    ProgressBar progress;
    TextView inlineStatus;
    WebView scanner;
    PermissionRequest cameraRequest;
    boolean busy=false,destroyed=false;
    interface Done {void accept(JSONObject result);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(NAV);getWindow().setNavigationBarColor(NAV);
        try(InputStream in=getAssets().open("curriculum.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[8192];int n;while((n=in.read(b))>=0)out.write(b,0,n);
            curriculum=new JSONObject(out.toString("UTF-8"));
        }catch(Exception ignored){}
        showLogin("");
    }
    static JSONObject obj(Object... kv){
        JSONObject j=new JSONObject();try{for(int i=0;i<kv.length;i+=2)j.put(String.valueOf(kv[i]),kv[i+1]==null?JSONObject.NULL:kv[i+1]);}catch(JSONException e){throw new IllegalArgumentException(e);}return j;
    }
    static JSONObject jo(JSONObject p,String key){JSONObject x=p.optJSONObject(key);return x==null?new JSONObject():x;}
    static JSONArray ja(JSONObject p,String key){JSONArray x=p.optJSONArray(key);return x==null?new JSONArray():x;}
    static JSONObject at(JSONArray a,int i){JSONObject x=a.optJSONObject(i);return x==null?new JSONObject():x;}
    static ArrayList<JSONObject> list(JSONArray a){ArrayList<JSONObject> xs=new ArrayList<>();for(int i=0;i<a.length();i++)if(a.optJSONObject(i)!=null)xs.add(a.optJSONObject(i));return xs;}
    static String str(JSONObject a,String k){return a.optString(k,"");}
    static String pct(JSONObject a,String k){return a.isNull(k)?"—":String.format(Locale.forLanguageTag("es-CL"),"%.0f%%",a.optDouble(k,0));}
    static String dateNow(){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setTimeZone(TimeZone.getTimeZone("America/Santiago"));return f.format(new Date());}
    int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    GradientDrawable box(int fill,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    TextView text(String s,int sp,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(sp);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setLineSpacing(dp(2),1f);return v;
    }
    void add(LinearLayout p,View v,int margin){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(margin);p.addView(v,lp);
    }
    void weight(LinearLayout p,View v,int margin){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(margin);p.addView(v,lp);}
    Button button(String s,int fill,int color,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(14);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setTextColor(color);b.setMinHeight(dp(48));
        b.setPadding(dp(12),dp(9),dp(12),dp(9));b.setBackground(box(fill,12,0));b.setOnClickListener(v->{if(!busy)action.run();});return b;
    }
    Button primary(String s,Runnable a){return button(s,TEAL,WHITE,a);}
    Button secondary(String s,Runnable a){return button(s,LIGHT,INK,a);}
    LinearLayout card(){LinearLayout l=vertical();l.setPadding(dp(15),dp(15),dp(15),dp(15));l.setBackground(box(WHITE,17,BORDER));return l;}
    void title(String s){add(content,text(s,23,INK,true),10);}
    void caption(LinearLayout l,String s){add(l,text(s,13,MUTED,false),8);}
    void heading(LinearLayout l,String s){add(l,text(s,17,INK,true),9);}
    EditText input(LinearLayout p,String label,String value,int type,boolean multiline){
        add(p,text(label,13,INK,true),4);
        EditText e=new EditText(this);e.setTextSize(15);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setInputType(type);e.setSingleLine(!multiline);if(multiline){e.setMinLines(2);e.setMaxLines(6);e.setGravity(Gravity.TOP);}
        e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setBackground(box(WHITE,9,BORDER));e.setText(value);e.setMinHeight(dp(46));add(p,e,12);return e;
    }
    Spinner spin(LinearLayout p,String label,String[] labels,int pick){
        add(p,text(label,13,INK,true),4);Spinner s=new Spinner(this);s.setBackground(box(WHITE,9,BORDER));
        adapter(s,labels,pick);s.setMinimumHeight(dp(48));add(p,s,12);return s;
    }
    void adapter(Spinner s,String[] labels,int pick){ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,labels);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);if(labels.length>0)s.setSelection(Math.max(0,Math.min(pick,labels.length-1)));}
    String selected(Spinner s){Object o=s.getSelectedItem();return o==null?"":o.toString();}
    String read(EditText e){return e.getText().toString().trim();}
    String password(EditText e){return e.getText().toString();}
    int index(String[] a,String target){for(int i=0;i<a.length;i++)if(a[i].equals(target))return i;return 0;}
    void setBusy(boolean value){busy=value;if(progress!=null)progress.setVisibility(value?View.VISIBLE:View.GONE);}
    void alert(String s){if(!destroyed&&!isFinishing())new AlertDialog.Builder(this).setMessage(s).setPositiveButton("Entendido",null).show();}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void call(String action,JSONObject data,Done done){
        if(busy||destroyed)return;setBusy(true);final String sent=token;
        executor.execute(()->{
            try{
                JSONObject res=NativeRpc.call(action,data,sent);
                runOnUiThread(()->{if(destroyed||isFinishing())return;setBusy(false);try{done.accept(res);}catch(Exception e){alert("No se pudo mostrar la información. Actualiza la pantalla.");}});
            }catch(Exception e){
                runOnUiThread(()->{if(destroyed||isFinishing())return;setBusy(false);
                    String msg=e instanceof NativeRpc.RpcError?e.getMessage():"No se pudo conectar con AulaCheck. Comprueba Internet e intenta nuevamente.";
                    String code=e instanceof NativeRpc.RpcError?((NativeRpc.RpcError)e).code:"error";
                    if("auth".equals(code)){token="";home=new JSONObject();showLogin(msg);}
                    else if("change".equals(code)&&!token.isEmpty())showPassword(msg);
                    else alert(msg);
                });
            }
        });
    }
    void frame(String page,String label,boolean signed){
        screen=page;root=vertical();root.setBackgroundColor(BG);root.setLayoutParams(new LinearLayout.LayoutParams(-1,-1));
        LinearLayout bar=horizontal();bar.setPadding(dp(16),dp(12),dp(12),dp(12));bar.setBackgroundColor(NAV);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_aulacheck);LinearLayout.LayoutParams il=new LinearLayout.LayoutParams(dp(42),dp(42));il.rightMargin=dp(10);bar.addView(logo,il);
        LinearLayout brand=vertical();brand.addView(text("AulaCheck",20,WHITE,true));brand.addView(text(label,12,Color.rgb(194,227,229),false));LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);bar.addView(brand,bp);
        if(signed)bar.addView(button("Menú",Color.rgb(42,79,95),WHITE,this::showMenu));
        root.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);root.addView(progress,new LinearLayout.LayoutParams(-1,dp(4)));progress.setVisibility(busy?View.VISIBLE:View.GONE);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);content=vertical();content.setPadding(dp(16),dp(18),dp(16),dp(20));scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(signed){
            nav=horizontal();nav.setPadding(dp(5),dp(5),dp(5),dp(5));nav.setBackgroundColor(WHITE);
            navItem("⌂","Inicio","home",()->showHome());navItem("▣","Escanear","scan",()->refresh(()->showSessions("scan")));navItem("▤","Tickets","tickets",()->refresh(this::showTickets));navItem("▥","Resultados","results",()->refresh(()->showSessions("results")));navItem("☰","Menú","menu",this::showMenu);
            root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
        }
        setContentView(root);
    }
    void navItem(String icon,String label,String key,Runnable a){
        Button b=button(icon+"\n"+label,key.equals(screen)?LIGHT:WHITE,key.equals(screen)?TEAL:MUTED,a);b.setTextSize(11);b.setMinHeight(dp(57));b.setPadding(0,dp(6),0,dp(6));weight(nav,b,1);
    }
    void showLogin(String message){
        token="";home=new JSONObject();frame("login","Evaluación formativa",false);
        LinearLayout c=card();add(c,text("Iniciar sesión",25,INK,true),8);caption(c,"Ingresa con tu cuenta habitual de AulaCheck.");
        if(!message.isEmpty())add(c,text(message,13,DANGER,true),9);
        EditText e=input(c,"Correo electrónico","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,false);
        EditText p=input(c,"Contraseña","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD,false);
        e.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS);p.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);
        add(c,primary("Ingresar",()->{
            if(read(e).isEmpty()||password(p).isEmpty()){alert("Escribe tu correo y contraseña.");return;}
            call("login",obj("email",read(e),"password",password(p)),r->{p.setText("");token=str(r,"token");if(token.isEmpty()){showLogin("No se recibió una sesión válida.");return;}if(r.optBoolean("mustChange"))showPassword("");else refresh(this::showHome);});
        }),10);
        caption(c,"¿Olvidaste tu contraseña? Solicita una clave temporal al administrador.");
        add(content,c,15);add(content,text("AulaCheck Docente · v1.0.0 beta",12,MUTED,false),0);
    }
    void showPassword(String message){
        frame("password","Cambiar contraseña",false);LinearLayout c=card();heading(c,"Cambia tu contraseña");caption(c,"Usa al menos 15 caracteres.");if(!message.isEmpty())caption(c,message);
        EditText a=input(c,"Contraseña actual o temporal","",129,false),b=input(c,"Nueva contraseña","",129,false),d=input(c,"Repite la nueva contraseña","",129,false);
        add(c,primary("Guardar contraseña",()->{if(!password(b).equals(password(d))||password(b).trim().length()<15){alert("Comprueba la nueva contraseña y su confirmación.");return;}call("changePassword",obj("current",password(a),"next",password(b)),r->{token=str(r,"token");refresh(this::showHome);});}),8);
        add(c,secondary("Cerrar sesión",this::logout),0);add(content,c,0);
    }
    void refresh(Runnable after){if(token.isEmpty()){showLogin("");return;}call("mobileHome",obj(),r->{home=r;after.run();});}
    void logout(){
        if(token.isEmpty()){showLogin("");return;}
        new AlertDialog.Builder(this).setMessage("¿Cerrar tu sesión de AulaCheck?").setNegativeButton("Cancelar",null).setPositiveButton("Cerrar sesión",(d,w)->{
            call("logout",obj(),r->{token="";home=new JSONObject();showLogin("Sesión cerrada.");});
        }).show();
    }
    void showHome(){
        frame("home","Evaluación formativa",true);JSONObject u=jo(home,"u");
        LinearLayout hero=vertical();hero.setBackground(box(NAV,21,0));hero.setPadding(dp(18),dp(20),dp(18),dp(18));
        String name=str(u,"name");add(hero,text("¡Hola, "+(name.isEmpty()?"docente":name.split(" ")[0])+"!",27,WHITE,true),7);
        LinearLayout metrics=horizontal();metric(metrics,ja(home,"courses").length()+"","Cursos");metric(metrics,ja(home,"tickets").length()+"","Mis tickets");long open=list(ja(home,"sessions")).stream().filter(s->str(s,"status").equals("open")&&s.optBoolean("manage")).count();metric(metrics,""+open,"En curso");add(hero,metrics,0);add(content,hero,14);
        add(content,primary("▣   Escanear tickets  ›",()->refresh(()->showSessions("scan"))),14);
        tileRow("✧","Crear con IA",()->showCreate(true),"＋","Crear manualmente",()->showCreate(false));
        tileRow("▤","Mis tickets",()->refresh(this::showTickets),"▶","Proyección",()->refresh(()->showSessions("project")));
        tileRow("▥","Resultados",()->refresh(()->showSessions("results")),"♙","Mis cursos",()->refresh(this::showCourses));
        tileRow("▦","Calendario",()->refresh(this::showCalendar),"↻","Actualizar",()->refresh(this::showHome));
        title("Evaluaciones recientes");JSONArray ss=ja(home,"sessions");if(ss.length()==0)caption(content,"Todavía no hay sesiones.");
        for(int i=0;i<Math.min(3,ss.length());i++)sessionCard(at(ss,i),"results");
        add(content,text("AulaCheck Docente · v1.0.0 beta",12,MUTED,false),0);
    }
    void metric(LinearLayout row,String n,String label){LinearLayout c=vertical();c.setBackground(box(Color.rgb(36,72,88),13,0));c.setPadding(dp(9),dp(13),dp(9),dp(12));TextView t=text(n,24,Color.rgb(132,231,216),true);t.setGravity(Gravity.CENTER);add(c,t,4);TextView l=text(label,11,WHITE,false);l.setGravity(Gravity.CENTER);add(c,l,0);weight(row,c,6);}
    void tileRow(String x,String a,Runnable ar,String y,String b,Runnable br){LinearLayout r=horizontal();weight(r,tile(x,a,ar),9);weight(r,tile(y,b,br),0);add(content,r,10);}
    LinearLayout tile(String icon,String label,Runnable action){
        LinearLayout l=card();l.setMinimumHeight(dp(94));TextView i=text(icon,24,TEAL,true);i.setGravity(Gravity.CENTER);i.setBackground(box(LIGHT,10,0));l.addView(i,new LinearLayout.LayoutParams(dp(37),dp(37)));add(l,text(label,14,INK,true),0);l.setOnClickListener(v->{if(!busy)action.run();});l.setClickable(true);l.setFocusable(true);l.setContentDescription(label);return l;
    }
    void showMenu(){
        if(token.isEmpty())return;
        JSONObject u=jo(home,"u");String[] labels={"Inicio","Aplicar evaluación","Mis cursos","Mis tickets","Crear con IA","Crear manualmente","Calendario","Cambiar contraseña","Cerrar sesión"};
        new AlertDialog.Builder(this).setTitle(str(u,"name")).setItems(labels,(d,i)->{
            switch(i){case 0:showHome();break;case 1:refresh(()->showSessions("apply"));break;case 2:refresh(this::showCourses);break;case 3:refresh(this::showTickets);break;case 4:showCreate(true);break;case 5:showCreate(false);break;case 6:refresh(this::showCalendar);break;case 7:showPassword("");break;case 8:logout();break;}
        }).setNegativeButton("Cerrar",null).show();
    }
    void showCourses(){frame("courses","Mis cursos",true);title("Mis cursos");for(JSONObject c:list(ja(home,"courses"))){
        LinearLayout p=card();heading(p,str(c,"name"));caption(p,str(c,"level")+" · "+c.optInt("year")+" · "+c.optInt("students")+" estudiantes");
        add(p,secondary("Ver evaluaciones",()->showCourseSessions(str(c,"id"))),0);add(content,p,10);
    }if(ja(home,"courses").length()==0)caption(content,"No tienes cursos asignados.");}
    void showCourseSessions(String course){frame("results","Evaluaciones del curso",true);title("Evaluaciones");boolean any=false;for(JSONObject s:list(ja(home,"sessions")))if(str(s,"course").equals(course)){sessionCard(s,"results");any=true;}if(!any)caption(content,"No hay evaluaciones en este curso.");}
    void showCalendar(){frame("calendar","Calendario",true);title("Evaluaciones programadas");ArrayList<JSONObject> items=list(ja(home,"tickets"));items.removeIf(t->str(t,"plannedDate").isEmpty());items.sort(Comparator.comparing(t->str(t,"plannedDate")));for(JSONObject t:items){LinearLayout c=card();heading(c,str(t,"plannedDate")+" · "+str(t,"title"));caption(c,str(t,"subject")+" · "+t.optInt("count")+" preguntas");add(c,secondary("Ver ticket",()->viewTicket(str(t,"id"))),0);add(content,c,10);}if(items.isEmpty())caption(content,"No hay tickets programados.");}
    void showTickets(){frame("tickets","Mis tickets",true);title("Mis tickets");LinearLayout row=horizontal();weight(row,primary("Crear con IA",()->showCreate(true)),8);weight(row,secondary("Crear manual",()->showCreate(false)),0);add(content,row,12);
        for(JSONObject t:list(ja(home,"tickets"))){LinearLayout c=card();heading(c,str(t,"title"));caption(c,str(t,"subject")+" · "+str(t,"grade")+" · "+t.optInt("count")+" preguntas"+(str(t,"oa").isEmpty()?"":" · "+str(t,"oa")));LinearLayout actions=horizontal();weight(actions,secondary("Ver",()->viewTicket(str(t,"id"))),8);weight(actions,primary("Aplicar",()->newSession(str(t,"id"))),0);add(c,actions,0);add(content,c,10);}
        if(ja(home,"tickets").length()==0)caption(content,"No tienes tickets todavía.");
    }
    void viewTicket(String id){call("mobileTicket",obj("id",id),t->{frame("tickets","Detalle del ticket",true);title(str(t,"title"));caption(content,str(t,"subject")+" · "+str(t,"grade")+" · "+str(t,"oa"));int n=0;for(JSONObject q:list(ja(t,"questions"))){LinearLayout c=card();heading(c,""+(++n)+". "+str(q,"text"));JSONArray opts=ja(q,"opts");for(int k=0;k<opts.length();k++)add(c,text("ABCD".charAt(k)+". "+opts.optString(k)+(q.optInt("key",-1)==k?" ✓":""),14,INK,false),4);if(q.optBoolean("visual"))caption(c,"Contiene un recurso visual: visualízalo en la proyección del portal.");caption(c,str(q,"skill")+" · "+str(q,"difficulty"));add(content,c,10);}add(content,primary("Aplicar evaluación",()->newSession(id)),0);});}
    void showSessions(String mode){frame(mode,mode.equals("scan")?"Escanear":mode.equals("project")?"Proyección":"Evaluaciones",true);title(mode.equals("scan")?"Evaluaciones en curso":mode.equals("project")?"Controlar proyección":"Evaluaciones y resultados");
        if(mode.equals("apply")||mode.equals("scan"))add(content,secondary("Iniciar o continuar evaluación",()->newSession("")),12);boolean any=false;for(JSONObject s:list(ja(home,"sessions"))){boolean open=str(s,"status").equals("open"),manage=s.optBoolean("manage");if(mode.equals("scan")&&(!open||!manage)||mode.equals("project")&&(!manage||!open))continue;sessionCard(s,mode);any=true;}if(!any)caption(content,"No hay evaluaciones disponibles para esta acción.");
    }
    void sessionCard(JSONObject s,String mode){
        LinearLayout c=card();heading(c,str(s,"title"));caption(c,str(s,"courseName")+" · "+(str(s,"status").equals("open")?"En curso":"Cerrada"));
        add(c,text(s.optInt("done")+" de "+s.optInt("total")+" registrados · Logro "+pct(s,"pct"),14,TEAL,true),6);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(Math.max(1,s.optInt("total")));bar.setProgress(s.optInt("done"));add(c,bar,8);
        String id=str(s,"id");
        add(c,primary(mode.equals("scan")?"Escanear":mode.equals("project")?"Controles de proyección":"Abrir evaluación",()->{
            if(mode.equals("scan"))launchScanner(id);else loadSession(id,mode.equals("project"));
        }),0);add(content,c,11);
    }
    void newSession(String initialTicket){
        ArrayList<JSONObject> courses=list(ja(home,"courses")),tickets=list(ja(home,"tickets"));
        if(courses.isEmpty()||tickets.isEmpty()){alert("Necesitas un curso activo y un ticket. Crea o asigna estos elementos primero.");return;}
        frame("apply","Aplicar evaluación",true);title("Iniciar o continuar");
        LinearLayout c=card();String[] cn=courses.stream().map(x->str(x,"name")).toArray(String[]::new),tn=tickets.stream().map(x->str(x,"title")).toArray(String[]::new);int chosen=0;for(int i=0;i<tickets.size();i++)if(str(tickets.get(i),"id").equals(initialTicket))chosen=i;
        Spinner course=spin(c,"Curso",cn,0),ticket=spin(c,"Ticket",tn,chosen);CheckBox self=new CheckBox(this);self.setText("Incluir autoevaluación");add(c,self,12);caption(c,"Si existe una sesión abierta del mismo curso y ticket, AulaCheck la recuperará.");
        add(c,primary("Iniciar o continuar sesión",()->call("newSession",obj("course",str(courses.get(course.getSelectedItemPosition()),"id"),"ticket",str(tickets.get(ticket.getSelectedItemPosition()),"id"),"selfAssessment",self.isChecked()),r->loadSession(str(r,"id"),false))),0);add(content,c,0);
    }
    void loadSession(String id,boolean project){call("mobileSession",obj("id",id),s->showSession(s,project));}
    void showSession(JSONObject s,boolean project){
        String id=str(s,"id");JSONObject stats=jo(s,"stats");boolean manage=s.optBoolean("manage"),open=str(s,"status").equals("open");
        frame(project?"project":"results",project?"Control de proyección":"Resultados",true);title(str(s,"title"));caption(content,str(s,"courseName")+" · "+(open?"En curso":"Cerrada"));
        LinearLayout status=card();heading(status,"Resultados");add(status,text(stats.optInt("n")+" respondieron de "+stats.optInt("total"),17,INK,true),7);
        add(status,text("Logro "+pct(stats,"pct")+" · Ausentes "+stats.optInt("absent")+" · Sin respuesta "+stats.optInt("noresponse"),13,MUTED,false),8);
        LinearLayout actions=horizontal();if(open&&manage)weight(actions,primary("Escanear",()->launchScanner(id)),8);weight(actions,secondary("Actualizar",()->loadSession(id,project)),0);add(status,actions,0);add(content,status,12);
        if(manage&&open){
            LinearLayout p=card();heading(p,"Proyección en el computador");caption(p,"Controla la evaluación que está abierta en la pantalla de la sala.");
            add(p,text("Pregunta "+(s.optInt("index")+1)+" de "+ja(s,"questions").length()+" · "+(s.optBoolean("reveal")?"Soluciones visibles":"Soluciones ocultas"),14,INK,true),8);
            LinearLayout row=horizontal();weight(row,secondary("← Anterior",()->project(id,"prev",null)),8);weight(row,primary("Siguiente →",()->project(id,"next",null)),0);add(p,row,8);
            LinearLayout row2=horizontal();weight(row2,secondary(s.optBoolean("reveal")?"Ocultar solución":"Mostrar solución",()->project(id,"reveal",null)),8);weight(row2,secondary("Resultados",()->project(id,"results",null)),0);add(p,row2,8);
            LinearLayout row3=horizontal();weight(row3,secondary("Una pregunta",()->project(id,"question",null)),8);weight(row3,secondary("Todas",()->project(id,"all",null)),0);add(p,row3,8);
            LinearLayout row4=horizontal();weight(row4,secondary("Pausa",()->project(id,"wait",null)),8);weight(row4,secondary("Reiniciar",()->new AlertDialog.Builder(this).setMessage("¿Volver a la primera pregunta y ocultar soluciones?").setNegativeButton("Cancelar",null).setPositiveButton("Reiniciar",(d,w)->project(id,"restart",null)).show()),0);add(p,row4,8);
            LinearLayout row5=horizontal();weight(row5,secondary("Iniciar tiempo",()->project(id,"start",s.optInt("timer",60))),8);weight(row5,secondary("Detener",()->project(id,"stop",null)),0);add(p,row5,0);add(content,p,12);
        }
        if(project)return;
        title("Por pregunta");JSONArray qstats=ja(stats,"byQuestion"),qs=ja(s,"questions");
        for(int i=0;i<qstats.length();i++){JSONObject q=at(qstats,i),desc=at(qs,i);LinearLayout c=card();heading(c,"P"+(i+1)+". "+str(desc,"text"));JSONArray counts=ja(q,"counts");StringBuilder ans=new StringBuilder();for(int k=0;k<4;k++)ans.append(k>0?"   ":"").append("ABCD".charAt(k)).append(": ").append(counts.optInt(k));add(c,text(ans.toString(),14,TEAL,true),7);
            caption(c,q.optBoolean("annulled")?"Pregunta anulada":q.optBoolean("unscored")?"Sin calificación":"Correctas: "+q.optInt("correct")+" de "+q.optInt("n")+" · Omitidas: "+q.optInt("omissions"));if(desc.optBoolean("visual"))caption(c,"Incluye recurso visual en la proyección.");add(content,c,9);}
        title("Registro por estudiante");Map<String,JSONObject> records=new HashMap<>();for(JSONObject r:list(ja(s,"responses")))records.put(str(r,"student"),r);
        for(JSONObject r:list(ja(s,"roster"))){JSONObject prev=records.get(str(r,"id"));LinearLayout c=card();heading(c,r.optInt("number")+". "+str(r,"name"));String state=prev==null?"Pendiente":statusLabel(str(prev,"status"));
            add(c,text(state,14,prev==null?MUTED:TEAL,true),6);
            if(prev!=null&&str(prev,"status").equals("ok")){JSONArray vals=ja(prev,"answers");StringBuilder a=new StringBuilder();for(int k=0;k<vals.length();k++)a.append(k>0?" · ":"").append(k+1).append(": ").append(vals.isNull(k)?"—":""+"ABCD".charAt(Math.max(0,Math.min(3,vals.optInt(k,0)))));caption(c,a.toString());}
            if(manage)add(c,secondary(prev==null?"Registrar":"Editar respuesta / asistencia",()->editRecord(s,r,prev)),0);add(content,c,8);
        }
        if(open&&manage)add(content,button("Cerrar evaluación",Color.rgb(249,228,225),DANGER,()->{new AlertDialog.Builder(this).setTitle("Cerrar evaluación").setMessage("Los registros se conservarán. ¿Cerrar esta sesión sin publicar resultados a los estudiantes?").setNegativeButton("Cancelar",null).setPositiveButton("Cerrar",(d,w)->call("closeSession",obj("id",id,"publish",false),x->loadSession(id,false))).show();}),12);
    }
    String statusLabel(String x){switch(x){case "ok":return"Registrado";case"absent":return"Ausente";case"noresponse":return"Sin respuesta";default:return"Pendiente";}}
    void project(String id,String command,Integer timer){JSONObject p=timer==null?obj("id",id,"command",command):obj("id",id,"command",command,"timer",timer);call("projectionCommand",p,r->loadSession(id,true));}
    void editRecord(JSONObject s,JSONObject student,JSONObject prev){
        String id=str(s,"id");frame("edit","Editar registro",false);title(str(student,"name"));caption(content,str(s,"title"));
        LinearLayout c=card();String[] labels={"Registrado","Ausente","Sin respuesta"};String[] values={"ok","absent","noresponse"};int initial=prev==null?0:index(values,str(prev,"status"));Spinner status=spin(c,"Estado",labels,initial);
        final ArrayList<Spinner> answers=new ArrayList<>();JSONArray previous=prev==null?new JSONArray():ja(prev,"answers");
        for(int i=0;i<ja(s,"questions").length();i++){int v=previous.isNull(i)?0:Math.max(0,Math.min(4,previous.optInt(i,-1)+1));answers.add(spin(c,"Pregunta "+(i+1),new String[]{"Omitida","A","B","C","D"},v));}
        Spinner rating=s.optBoolean("selfAssessment")?spin(c,"Autoevaluación",new String[]{"No indicada","Comprendí","Tengo dudas","Necesito ayuda"},prev==null||prev.isNull("selfAssessment")?0:prev.optInt("selfAssessment")+1):null;
        EditText why=input(c,"Motivo de la corrección (opcional)","",InputType.TYPE_CLASS_TEXT,true);
        Runnable save=()->{
            String st=values[status.getSelectedItemPosition()];JSONArray a=new JSONArray();if(st.equals("ok"))for(Spinner x:answers)a.put(x.getSelectedItemPosition()==0?JSONObject.NULL:x.getSelectedItemPosition()-1);
            Object self=rating==null||rating.getSelectedItemPosition()==0?JSONObject.NULL:rating.getSelectedItemPosition()-1;
            JSONObject expected=obj("exists",prev!=null,"op",prev==null?"":str(prev,"op"),"at",prev==null?"":str(prev,"at"));
            call("correctRecord",obj("id",id,"student",str(student,"id"),"status",st,"answers",a,"selfAssessment",self,"expected",expected,"confirmClosed",str(s,"status").equals("closed"),"reason",read(why)),r->{toast("Registro guardado");loadSession(id,false);});
        };
        add(c,primary("Guardar registro",()->{if(str(s,"status").equals("closed"))new AlertDialog.Builder(this).setMessage("La evaluación está cerrada. ¿Confirmas modificar el resultado?").setNegativeButton("Cancelar",null).setPositiveButton("Confirmar",(d,w)->save.run()).show();else save.run();}),8);
        add(c,secondary("Cancelar",()->loadSession(id,false)),0);add(content,c,0);
    }
    // Curriculum is the exact local dataset already used by the web portal.
    static String[] grades(){return new String[]{"1° básico","2° básico","3° básico","4° básico","5° básico","6° básico","7° básico","8° básico"};}
    JSONObject gradeData(String grade){String k=grade.split("°")[0].trim();return jo(curriculum,k);}
    String[] subjects(String grade){ArrayList<String> x=new ArrayList<>();Iterator<String> it=gradeData(grade).keys();while(it.hasNext())x.add(it.next());Collections.sort(x);if(x.isEmpty())x.add("Matemática");return x.toArray(new String[0]);}
    static ArrayList<JSONArray> oaRows(JSONObject subject){JSONArray a=ja(subject,"oa");ArrayList<JSONArray> r=new ArrayList<>();for(int i=0;i<a.length();i++)if(a.optJSONArray(i)!=null)r.add(a.optJSONArray(i));return r;}
    static JSONArray skills(JSONObject subject){LinkedHashSet<String> names=new LinkedHashSet<>();JSONArray a=ja(subject,"skills");for(int i=0;i<a.length();i++){JSONArray r=a.optJSONArray(i);if(r!=null&&!r.optString(0).isEmpty())names.add(r.optString(0));}JSONArray x=new JSONArray();for(String s:names)x.put(s);return x;}
    static String norm(String s){return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}+","").replaceAll("[^a-z0-9 ]"," ");}
    void showCreate(boolean ai){
        frame("create",ai?"Crear con IA":"Crear manualmente",true);title(ai?"Crear ticket con IA":"Crear ticket manualmente");
        LinearLayout c=card();JSONObject aiStatus=jo(home,"ai");
        if(ai){caption(c,aiStatus.optBoolean("ready")?"Cupo IA disponible: "+aiStatus.optInt("remaining")+" intentos":"La IA institucional no está habilitada. Puedes volver a la creación manual.");}
        Spinner grade=spin(c,"Nivel",grades(),6);
        Spinner subject=spin(c,"Asignatura",subjects(selected(grade)),index(subjects(selected(grade)),"Matemática"));
        EditText topic=input(c,ai?"Tema o contenido":"Título del ticket","",InputType.TYPE_CLASS_TEXT,true);
        Spinner oa=spin(c,"Objetivo de aprendizaje",new String[]{"Sin seleccionar"},0);
        TextView oaDetail=text("",12,MUTED,false);add(c,oaDetail,8);
        final ArrayList<JSONArray> objectives=new ArrayList<>();
        Runnable loadOa=()->{
            objectives.clear();objectives.addAll(oaRows(jo(gradeData(selected(grade)),selected(subject))));
            ArrayList<String> o=new ArrayList<>();o.add("Sin seleccionar");for(JSONArray x:objectives){String detail=x.optString(3);o.add(x.optString(1)+" · "+x.optString(2)+" · "+detail.substring(0,Math.min(78,detail.length()))+(detail.length()>78?"…":""));}
            adapter(oa,o.toArray(new String[0]),0);oaDetail.setText("");
        };
        AdapterView.OnItemSelectedListener gl=new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){} public void onItemSelected(AdapterView<?> p,View v,int pos,long id){String[] sub=subjects(selected(grade));adapter(subject,sub,index(sub,"Matemática"));loadOa.run();}};
        grade.setOnItemSelectedListener(gl);subject.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int pos,long id){loadOa.run();}});
        oa.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int pos,long id){oaDetail.setText(pos>0&&pos<=objectives.size()?objectives.get(pos-1).optString(3):"Elige un OA para el seguimiento curricular.");}});
        loadOa.run();
        if(ai)add(c,secondary("Sugerir OA según el tema",()->{
            String raw=norm(read(topic));String[] terms=raw.split(" +");int best=0,score=0;for(int i=0;i<objectives.size();i++){String hay=norm(objectives.get(i).optString(3));int points=0;for(String w:terms)if(w.length()>=4&&hay.contains(w))points++;if(points>score){score=points;best=i+1;}}
            if(best>0){oa.setSelection(best);toast("Sugerencia orientativa. Comprueba el OA.");}else alert("No se encontró una coincidencia clara. Selecciona un OA manualmente.");
        }),8);
        String[] countOptions=new String[10];for(int i=0;i<10;i++)countOptions[i]=""+(i+1);Spinner count=spin(c,"Cantidad de preguntas",countOptions,2);
        String[] dif={"Progresiva","Fácil","Media","Difícil"},lev={"Combinadas","Recordar","Comprender","Aplicar","Analizar","Evaluar","Crear"};
        Spinner difficult=ai?spin(c,"Dificultad",dif,0):null,level=ai?spin(c,"Nivel cognitivo",lev,0):null;
        CheckBox privacy=new CheckBox(this);privacy.setText("Confirmo que el tema no contiene datos personales o confidenciales.");if(ai)add(c,privacy,12);
        add(c,primary(ai?"Generar preguntas":"Preparar preguntas",()->{
            String topicText=read(topic);if(topicText.isEmpty()){alert(ai?"Escribe el contenido.":"Escribe un título.");return;}
            if(ai&&!privacy.isChecked()){alert("Confirma que no enviarás datos personales.");return;}
            if(ai&&!aiStatus.optBoolean("ready")){alert("La IA institucional no está habilitada. Puedes crear manualmente.");return;}
            JSONArray chosen=oa.getSelectedItemPosition()>0&&oa.getSelectedItemPosition()<=objectives.size()?objectives.get(oa.getSelectedItemPosition()-1):new JSONArray();
            final String g=selected(grade),sub=selected(subject),oaCode=chosen.optString(1),axis=chosen.optString(2);
            JSONArray skillOptions=skills(jo(gradeData(g),sub));int n=count.getSelectedItemPosition()+1;
            JSONObject meta=obj("title",topicText,"subject",sub,"grade",g,"oa",oaCode,"axis",axis,"type","Salida","plannedDate",dateNow(),"period",dateNow().substring(0,4),"shared",false,"saveToBank",true);
            if(ai){
                JSONObject req=obj("subject",sub,"grade",g,"topic",topicText,"oa",oaCode,"axis",axis,"oaStatement",chosen.optString(3).substring(0,Math.min(1800,chosen.optString(3).length())),"skillOptions",skillOptions,"skill","","count",n,"difficulty",selected(difficult),"level",selected(level),"feedback",true,"distractors",true,"accessible",false,"visualMode","none","noPersonalData",true);
                call("generateCentralAI",req,r->{JSONObject draft=jo(r,"draft");try{meta.put("title",str(draft,"title"));}catch(Exception ignored){}try{home.put("ai",jo(r,"status"));}catch(Exception ignored){}editor(meta,ja(draft,"questions"),skillOptions);});
            }else{
                JSONArray qs=new JSONArray();for(int i=0;i<n;i++)qs.put(obj("text","","opts",new JSONArray(Arrays.asList("","","","")),"key",0,"subject",sub,"grade",g,"oa",oaCode,"axis",axis,"level","Comprender","difficulty","Media"));
                editor(meta,qs,skillOptions);
            }
        }),0);if(ai)caption(c,"Esta versión nativa genera preguntas de texto. Para imágenes y recursos visuales avanzados, utiliza el editor del portal.");
        add(content,c,0);
    }
    static final class QuestionInput {
        JSONObject original;EditText stem,feedback;EditText[] options=new EditText[4];Spinner key,skill,level,difficulty;
    }
    void editor(JSONObject meta,JSONArray questions,JSONArray skills){
        frame("editor","Revisar ticket",false);title("Revisar y guardar");LinearLayout m=card();
        EditText name=input(m,"Título",str(meta,"title"),InputType.TYPE_CLASS_TEXT,false);caption(m,str(meta,"grade")+" · "+str(meta,"subject")+" · "+str(meta,"oa")+" · "+str(meta,"axis"));
        EditText date=input(m,"Fecha prevista (AAAA-MM-DD)",str(meta,"plannedDate"),InputType.TYPE_CLASS_DATETIME|InputType.TYPE_DATETIME_VARIATION_DATE,false);
        add(m,secondary("Elegir fecha",()->{Calendar now=Calendar.getInstance();new DatePickerDialog(this,(v,y,mo,day)->date.setText(String.format(Locale.US,"%04d-%02d-%02d",y,mo+1,day)),now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show();}),8);
        add(content,m,10);ArrayList<QuestionInput> inputs=new ArrayList<>();
        String[] levels={"Recordar","Comprender","Aplicar","Analizar","Evaluar","Crear"},diff={"Fácil","Media","Difícil"};
        ArrayList<String> skillLabels=new ArrayList<>();skillLabels.add("Sin seleccionar");for(int i=0;i<skills.length();i++)skillLabels.add(skills.optString(i));
        final String[] skillChoices=skillLabels.toArray(new String[0]);
        for(int i=0;i<questions.length();i++){JSONObject q=at(questions,i);QuestionInput f=new QuestionInput();f.original=q;LinearLayout c=card();heading(c,"Pregunta "+(i+1));f.stem=input(c,"Enunciado",str(q,"text"),InputType.TYPE_CLASS_TEXT,true);for(int k=0;k<4;k++)f.options[k]=input(c,"Alternativa "+"ABCD".charAt(k),ja(q,"opts").optString(k),InputType.TYPE_CLASS_TEXT,true);
            f.key=spin(c,"Respuesta correcta",new String[]{"A","B","C","D"},q.optInt("key",0));f.skill=spin(c,"Habilidad",skillChoices,index(skillChoices,str(q,"skill")));f.level=spin(c,"Nivel cognitivo",levels,index(levels,str(q,"level")));f.difficulty=spin(c,"Dificultad",diff,index(diff,str(q,"difficulty")));f.feedback=input(c,"Retroalimentación",str(q,"feedback"),InputType.TYPE_CLASS_TEXT,true);inputs.add(f);add(content,c,12);}
        add(content,primary("Guardar ticket",()->{
            if(read(name).isEmpty()){alert("Escribe el título.");return;}String planned=read(date);if(!planned.isEmpty()&&!planned.matches("\\d{4}-\\d{2}-\\d{2}")){alert("Usa una fecha AAAA-MM-DD.");return;}
            JSONArray out=new JSONArray();for(int i=0;i<inputs.size();i++){QuestionInput f=inputs.get(i);if(read(f.stem).isEmpty()){alert("Falta el enunciado de la pregunta "+(i+1));return;}JSONArray opts=new JSONArray();HashSet<String> unique=new HashSet<>();for(EditText e:f.options){String v=read(e);if(v.isEmpty()||!unique.add(v)){alert("Completa cuatro alternativas diferentes en la pregunta "+(i+1));return;}opts.put(v);}
                JSONObject q=obj("text",read(f.stem),"opts",opts,"key",f.key.getSelectedItemPosition(),"subject",str(meta,"subject"),"grade",str(meta,"grade"),"oa",str(meta,"oa"),"axis",str(meta,"axis"),"skill",f.skill.getSelectedItemPosition()==0?"":selected(f.skill),"level",selected(f.level),"difficulty",selected(f.difficulty),"feedback",read(f.feedback));
                // Keep generated distractor notes only when the alternatives/key have not changed.
                try{if(opts.toString().equals(ja(f.original,"opts").toString())&&f.original.optInt("key")==f.key.getSelectedItemPosition())q.put("distractors",ja(f.original,"distractors"));q.put("indicator",str(f.original,"indicator"));}catch(Exception ignored){}out.put(q);
            }
            try{meta.put("title",read(name)).put("plannedDate",planned).put("questions",out);}catch(Exception ignored){}
            call("saveTicket",meta,r->{toast("Ticket guardado");refresh(this::showTickets);});
        }),12);add(content,secondary("Cancelar",()->new AlertDialog.Builder(this).setMessage("¿Descartar el borrador sin guardar?").setNegativeButton("Continuar editando",null).setPositiveButton("Descartar",(d,w)->showHome()).show()),0);
    }
    void launchScanner(String id){
        call("scanLaunch",obj("id",id),r->{
            String d=str(r,"deployment"),cap=str(r,"token");
            if(!d.matches("[A-Za-z0-9_-]{4,200}")||!cap.matches("[a-f0-9]{64}")){alert("No se pudo autorizar el escáner.");return;}
            openScanner(id,SCANNER+"?v=0.3.4&r="+System.currentTimeMillis()+"#acj="+d+"."+cap);
        });
    }
    boolean trustedScanner(String value){
        if(value==null)return false;
        Uri u=Uri.parse(value);String p=u.getPath();
        return "https".equals(u.getScheme())&&"jrcasti.github.io".equalsIgnoreCase(u.getHost())&&(u.getPort()==-1||u.getPort()==443)&&u.getUserInfo()==null&&("/-aulacheck-escaner/".equals(p)||"/-aulacheck-escaner/index.html".equals(p));
    }
    boolean trustedCamera(PermissionRequest r){
        Uri u=r.getOrigin();return scanner!=null&&trustedScanner(scanner.getUrl())&&"https".equals(u.getScheme())&&"jrcasti.github.io".equalsIgnoreCase(u.getHost())&&(u.getPort()==-1||u.getPort()==443)&&Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE);
    }
    void openScanner(String id,String url){
        screen="scanner";scannerSession=id;progress=null;root=vertical();root.setBackgroundColor(NAV);
        LinearLayout toolbar=horizontal();toolbar.setPadding(dp(9),dp(7),dp(9),dp(7));
        Button back=secondary("‹ Volver",this::leaveScanner);toolbar.addView(back,new LinearLayout.LayoutParams(-2,-2));
        TextView title=text("Escáner",18,WHITE,true);title.setGravity(Gravity.CENTER);toolbar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        toolbar.addView(secondary("Respaldo",this::exportScanner),new LinearLayout.LayoutParams(-2,-2));add(root,toolbar,0);
        scanner=new WebView(this);scanner.setBackgroundColor(BG);
        WebSettings w=scanner.getSettings();w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);w.setAllowFileAccess(false);w.setAllowContentAccess(false);w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);w.setSafeBrowsingEnabled(true);
        scanner.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return req.isForMainFrame()&&!trustedScanner(req.getUrl().toString());}
            @Override public void onPageStarted(WebView v,String u,android.graphics.Bitmap icon){if(!trustedScanner(u)){v.stopLoading();alert("Se bloqueó una navegación fuera del escáner.");}}
        });
        scanner.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest r){runOnUiThread(()->{
                if(!trustedCamera(r)){r.deny();return;}
                if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)r.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                else{if(cameraRequest!=null)cameraRequest.deny();cameraRequest=r;requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA_CODE);}
            });}
            @Override public void onPermissionRequestCanceled(PermissionRequest r){if(cameraRequest==r)cameraRequest=null;}
            @Override public boolean onJsConfirm(WebView v,String u,String msg,JsResult r){
                if(!trustedScanner(u)){r.cancel();return true;}
                new AlertDialog.Builder(MainActivity.this).setMessage(msg).setPositiveButton("Aceptar",(d,n)->r.confirm()).setNegativeButton("Cancelar",(d,n)->r.cancel()).setOnCancelListener(d->r.cancel()).show();return true;
            }
            @Override public boolean onJsAlert(WebView v,String u,String msg,JsResult r){
                if(!trustedScanner(u)){r.cancel();return true;}
                new AlertDialog.Builder(MainActivity.this).setMessage(msg).setPositiveButton("Aceptar",(d,n)->r.confirm()).setOnCancelListener(d->r.cancel()).show();return true;
            }
        });
        scanner.setDownloadListener((u,ua,cd,mime,len)->{if(u!=null&&u.startsWith("blob:")&&scanner!=null&&trustedScanner(scanner.getUrl()))exportScanner();});
        root.addView(scanner,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);scanner.loadUrl(url);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code==CAMERA_CODE&&cameraRequest!=null){PermissionRequest r=cameraRequest;cameraRequest=null;if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED&&trustedCamera(r))r.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});else{r.deny();toast("Permite la cámara para escanear tickets.");}}
    }
    void exportScanner(){
        if(scanner==null||!trustedScanner(scanner.getUrl()))return;
        scanner.evaluateJavascript("(function(){if(typeof st==='undefined'||!st.packet)return '';return JSON.stringify({kind:'aulacheck-results-v1',session:st.packet.session,records:[...st.records.values()]});})()",value->{
            try{Object raw=new JSONTokener(value).nextValue();if(!(raw instanceof String))throw new JSONException("vacío");JSONObject j=new JSONObject((String)raw);
                if(!"aulacheck-results-v1".equals(str(j,"kind"))||!scannerSession.equals(str(j,"session"))||ja(j,"records").length()>200)throw new JSONException("inválido");
                pendingExport=j.toString();Intent pick=new Intent(Intent.ACTION_CREATE_DOCUMENT);pick.setType("application/json");pick.addCategory(Intent.CATEGORY_OPENABLE);pick.putExtra(Intent.EXTRA_TITLE,"AulaCheck_respuestas_"+dateNow()+".json");startActivityForResult(pick,EXPORT_CODE);
            }catch(Exception e){pendingExport="";alert("No hay una sesión de escaneo lista para respaldar.");}
        });
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code==EXPORT_CODE){String copy=pendingExport;pendingExport="";if(result==RESULT_OK&&data!=null&&data.getData()!=null&&!copy.isEmpty()){
            try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IOException();out.write(copy.getBytes(StandardCharsets.UTF_8));toast("Respaldo guardado. Contiene respuestas, no fotografías.");}catch(Exception e){alert("No se pudo guardar el respaldo.");}
        }}
    }
    void leaveScanner(){
        if(scanner==null)return;
        scanner.evaluateJavascript("(function(){try{return [...st.records.values()].filter(r=>st.send.get(r.op)!=='confirmado').length;}catch(e){return -1;}})()",value->{
            if("0".equals(value)){exitScanner();return;}
            new AlertDialog.Builder(this).setTitle("Salir del escáner").setMessage("Comprueba que los registros estén confirmados en el portal. Si hay respuestas pendientes, exporta un respaldo antes de salir.").setNegativeButton("Continuar",null).setNeutralButton("Respaldar",(d,w)->exportScanner()).setPositiveButton("Salir",(d,w)->exitScanner()).show();
        });
    }
    void exitScanner(){String id=scannerSession;destroyScanner();scannerSession="";frame("results","Resultados",true);title("Actualizando evaluación…");loadSession(id,false);}
    void destroyScanner(){
        if(cameraRequest!=null){cameraRequest.deny();cameraRequest=null;}
        if(scanner!=null){WebView v=scanner;scanner=null;v.stopLoading();v.evaluateJavascript("try{stopCamera()}catch(e){}",null);ViewGroup p=(ViewGroup)v.getParent();if(p!=null)p.removeView(v);v.destroy();}
    }
    @Override protected void onPause(){super.onPause();if(scanner!=null){scanner.evaluateJavascript("try{if(st.stream)stopCamera()}catch(e){}",null);scanner.onPause();}}
    @Override protected void onResume(){super.onResume();if(scanner!=null)scanner.onResume();}
    @Override public void onBackPressed(){
        if(busy){toast("Espera a que termine la operación.");return;}
        if(scanner!=null){leaveScanner();return;}
        if("login".equals(screen)){super.onBackPressed();return;}
        if("password".equals(screen)){logout();return;}
        if("home".equals(screen)){logout();return;}
        if("create".equals(screen)||"editor".equals(screen)||"edit".equals(screen)){new AlertDialog.Builder(this).setMessage("¿Volver sin guardar el borrador?").setNegativeButton("Continuar",null).setPositiveButton("Volver",(d,w)->showHome()).show();return;}
        showHome();
    }
    @Override protected void onDestroy(){destroyed=true;token="";pendingExport="";destroyScanner();executor.shutdownNow();super.onDestroy();}
}
