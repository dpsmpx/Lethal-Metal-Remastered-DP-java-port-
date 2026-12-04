import com.dpsmpx.lethalmetal.ResourceIndex;
import com.dpsmpx.lethalmetal.ResourceBytes;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class ResourceIndexTest {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    public static void main(String[] args)throws Exception{
        Path root=Paths.get(args[0]);
        ResourceBytes bytes=new ResourceBytes(name->Files.newInputStream(root.resolve(name)));
        ResourceIndex index=new ResourceIndex();
        for(int i=1;i<=4;i++){
            String name="0"+i+".data";
            try(InputStream s=bytes.open(name)){index.addArchive(name,s);}
        }
        check(index.count()==32,"entry count");
        for(String id:new String[]{"PLAY","FONT","APLA","ASHO","ASLA","ANI2"}){
            ResourceIndex.Entry e=index.entry(id);
            byte[] original=Files.readAllBytes(root.resolve(e.file));
            try(InputStream s=bytes.slice(e.file,e.offset,e.size)){
                check(Arrays.equals(ResourceBytes.read(s,ResourceBytes.MAX_BYTES),Arrays.copyOfRange(original,e.offset,e.offset+e.size)),"exact slice "+id);
                check(s.read()==-1,"chunk boundary");
            }
        }
        check(bytes.loads()==4,"one physical read per archive");
        try(InputStream a=bytes.open("01.data");InputStream b=bytes.open("01.data")){
            check(a.read()==b.read(),"independent stream start");a.read();check(b.read()!=-1,"independent stream cursor");
        }
        try{index.entry("NONE");throw new AssertionError("unknown entry accepted");}catch(IllegalArgumentException expected){}
        try{bytes.slice("01.data",Integer.MAX_VALUE,4);throw new AssertionError("out-of-range slice accepted");}catch(IOException expected){}
        byte[] bad=Files.readAllBytes(root.resolve("01.data"));bad[6]=(byte)255;
        try{new ResourceIndex().addArchive("bad",new ByteArrayInputStream(bad));throw new AssertionError("bad archive accepted");}catch(IOException expected){}
        try{new ResourceIndex().addArchive("truncated",new ByteArrayInputStream(Arrays.copyOf(bad,5)));throw new AssertionError("truncated accepted");}catch(IOException expected){}
        check(bytes.cachedBytes()<=ResourceBytes.MAX_BYTES,"cache budget");
        System.out.println("PASS: original archive index, 32 entries, exact bounded slices, cache reuse and malformed input rejection");
    }
}
