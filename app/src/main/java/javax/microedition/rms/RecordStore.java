package javax.microedition.rms;
import android.content.SharedPreferences;
import android.util.Base64;
import com.dpsmpx.lethalmetal.RuntimeBridge;
import java.util.*;
public final class RecordStore {
    private static SharedPreferences prefs(){return RuntimeBridge.context.getSharedPreferences("original-rms",0);}
    private final String prefix;
    private RecordStore(String name){prefix=name+"/";}
    public static String[] listRecordStores(){
        Set<String> names=new HashSet<>();for(String key:prefs().getAll().keySet())if(key.endsWith("/count"))names.add(key.substring(0,key.length()-6));
        return names.isEmpty()?null:names.toArray(new String[0]);
    }
    public static RecordStore openRecordStore(String name,boolean create)throws RecordStoreException{
        RecordStore s=new RecordStore(name);if(!prefs().contains(s.prefix+"count")){if(!create)throw new RecordStoreException(name);prefs().edit().putInt(s.prefix+"count",0).commit();}return s;
    }
    public static void deleteRecordStore(String name)throws RecordStoreException{
        SharedPreferences.Editor e=prefs().edit();for(String key:prefs().getAll().keySet())if(key.startsWith(name+"/"))e.remove(key);e.commit();
    }
    public static synchronized void replaceRecords(String name,byte[][] records)throws RecordStoreException{
        String prefix=name+"/";
        SharedPreferences.Editor e=prefs().edit();
        for(String key:prefs().getAll().keySet())if(key.startsWith(prefix))e.remove(key);
        for(int i=0;i<records.length;i++)e.putString(prefix+(i+1),Base64.encodeToString(records[i],Base64.NO_WRAP));
        e.putInt(prefix+"count",records.length);
        if(!e.commit())throw new RecordStoreException("Atomic save failed");
    }
    public int addRecord(byte[] b,int offset,int length)throws RecordStoreException{
        int id=prefs().getInt(prefix+"count",0)+1;setRecord(id,b,offset,length);return id;
    }
    public void setRecord(int id,byte[] b,int offset,int length)throws RecordStoreException{
        if(id<=0)throw new RecordStoreException("Invalid record");if(!prefs().edit().putString(prefix+id,Base64.encodeToString(Arrays.copyOfRange(b,offset,offset+length),Base64.NO_WRAP)).putInt(prefix+"count",Math.max(id,prefs().getInt(prefix+"count",0))).commit())throw new RecordStoreException("Write failed");
    }
    public byte[] getRecord(int id)throws RecordStoreException{
        try{
            String value=prefs().getString(prefix+id,null);
            if(value==null)throw new RecordStoreException("No record "+id);
            return Base64.decode(value,Base64.DEFAULT);
        }catch(IllegalArgumentException | ClassCastException e){
            throw new RecordStoreException("Corrupted record "+id);
        }
    }
    public void closeRecordStore()throws RecordStoreException{}
}
