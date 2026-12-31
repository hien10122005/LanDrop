package vn.landroplocal.transfer;
import android.app.job.*;
import android.content.*;
import android.database.Cursor;
import android.net.*;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.util.*;
import java.io.*;import java.net.ProtocolException;
import org.json.*;

public class Backup extends JobService {
    static final int ID=35877;
    volatile Thread worker;
    static void schedule(Context c,boolean charging){
        JobScheduler scheduler=c.getSystemService(JobScheduler.class);
        JobInfo job=new JobInfo.Builder(ID,new ComponentName(c,Backup.class))
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setRequiresCharging(charging)
          .setPeriodic(30*60*1000L).setPersisted(true).build();
        if(scheduler.schedule(job)!=JobScheduler.RESULT_SUCCESS)throw new IllegalStateException();
    }
    static int sync(Context c)throws Exception{
        SharedPreferences p=c.getSharedPreferences("lan",0);
        ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
        NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
        if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||cm.isActiveNetworkMetered())
            throw new ProtocolException("Sao lưu cần Wi-Fi không giới hạn dữ liệu.");
        String tree=p.getString("tree",""),pin=p.getString("pin",""),key=p.getString("session","");
        if(tree.isEmpty()||pin.isEmpty()||key.isEmpty())throw new ProtocolException("Cần chọn thư mục và ghi nhớ máy.");
        Link link=new Link(p.getString("base",""),key,pin);
        JSONObject state=(JSONObject)link.post("state",new JSONObject());
        if(!state.optBoolean("trusted"))throw new SecurityException();
        ContentResolver resolver=c.getContentResolver();
        Uri uri=Uri.parse(tree);
        ArrayDeque<String> queue=new ArrayDeque<>();
        queue.add(DocumentsContract.getTreeDocumentId(uri));
        Set<String> visited=new HashSet<>();
        SharedPreferences sent=c.getSharedPreferences("backed",0);
        int total=0;
        while(!queue.isEmpty()){
            String parent=queue.removeFirst();
            if(!visited.add(parent))continue;
            Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(uri,parent);
            try(Cursor cursor=resolver.query(children,new String[]{Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED},null,null,null)){
                if(cursor==null)throw new IOException();
                while(cursor.moveToNext()){
                    if(Thread.currentThread().isInterrupted()||!key.equals(p.getString("session",""))||!tree.equals(p.getString("tree","")))throw new InterruptedIOException();
                    String id=cursor.getString(0),name=cursor.getString(1),mime=cursor.getString(2);
                    if(Document.MIME_TYPE_DIR.equals(mime)){queue.addLast(id);continue;}
                    if(mime==null||(!mime.startsWith("image/")&&!mime.startsWith("video/")))continue;
                    String tag=pin+":"+tree+":"+id;
                    String rev=cursor.getLong(3)+":"+cursor.getLong(4);
                    if(cursor.getLong(4)>0&&rev.equals(sent.getString(tag,"")))continue;
                    if(cursor.isNull(3))continue;
                    final Uri docUri=DocumentsContract.buildDocumentUriUsingTree(uri,id);
                    link.send(()->resolver.openInputStream(docUri),name,cursor.getLong(3),"host","backup","","",0,(pct,sentBytes)->{},new java.util.concurrent.atomic.AtomicBoolean(false));
                    sent.edit().putString(tag,rev).apply();total++;
                }
            }
        }
        p.edit().putString("last","Lần gần nhất · "+new Date().toLocaleString()+" · "+total+" file").apply();
        return total;
    }
    public boolean onStartJob(JobParameters params){
        worker=new Thread(()->{
            boolean retry=false;
            try{sync(this);}catch(Exception e){retry=true;}
            if(!Thread.currentThread().isInterrupted())jobFinished(params,retry);
        });
        worker.start();return true;
    }
    public boolean onStopJob(JobParameters params){if(worker!=null)worker.interrupt();return true;}
}

