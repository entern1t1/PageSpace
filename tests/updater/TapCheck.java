package updater.qa;
import android.app.*;import android.content.*;import android.os.*;
public class TapCheck extends Instrumentation{
 Bundle args;
 @Override public void onCreate(Bundle b){args=b;start();}
 @Override public void onStart(){Bundle o=new Bundle();long recent=getTargetContext().getSharedPreferences("release_update",0).getLong("attempted",0);long before=Long.parseLong(args.getString("after","0"));boolean ok=recent>=before&&recent>0;o.putString("stream",(ok?"PASS actual manual tap wrote recent attempt":"FAIL manual tap not observed")+" "+recent+" >= "+before+"\n");finish(ok?Activity.RESULT_OK:Activity.RESULT_CANCELED,o);}
}