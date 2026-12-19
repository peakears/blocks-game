package android.content; import java.util.*;
public class SharedPreferences{ Map<String,Object> m=new HashMap<String,Object>();
 public int getInt(String k,int d){return m.containsKey(k)?(Integer)m.get(k):d;}
 public boolean getBoolean(String k,boolean d){return m.containsKey(k)?(Boolean)m.get(k):d;}
 public String getString(String k,String d){return m.containsKey(k)?(String)m.get(k):d;}
 public Editor edit(){return new Editor();}
 public class Editor{public Editor putInt(String k,int v){m.put(k,v);return this;} public Editor putBoolean(String k,boolean v){m.put(k,v);return this;} public Editor putString(String k,String v){m.put(k,v);return this;} public void apply(){}}}
