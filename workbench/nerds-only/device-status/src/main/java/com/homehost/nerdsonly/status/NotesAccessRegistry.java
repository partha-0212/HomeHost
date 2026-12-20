package com.homehost.nerdsonly.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** Process-scoped read-only Notes source shared by J.A.R.V.I.S., Mochi and the host. */
public final class NotesAccessRegistry {
    private static final Object LOCK=new Object();
    private static final List<Registration> REGISTRATIONS=new ArrayList<>();
    private static NotesSource source;
    private NotesAccessRegistry(){}

    public static void install(NotesSource next){
        if(next==null)throw new IllegalArgumentException("A Notes source is required.");
        synchronized(LOCK){
            if(next==source)return;
            NotesSource previous=source; source=next;
            if(previous!=null)previous.close();
            for(Registration r:new ArrayList<>(REGISTRATIONS))r.bind(next);
        }
    }
    public static void clear(){
        synchronized(LOCK){
            NotesSource previous=source;source=null;
            if(previous!=null)previous.close();
            for(Registration r:new ArrayList<>(REGISTRATIONS))r.bind(null);
        }
    }
    public static NotesSnapshot currentSnapshot(){
        synchronized(LOCK){return source==null
            ?NotesSnapshot.unavailable("The authenticated Notes source is not installed.")
            :source.currentSnapshot();}
    }
    public static NotesSource.Subscription observe(Executor executor,NotesSource.Observer observer){
        if(executor==null||observer==null)throw new IllegalArgumentException("Executor and observer are required.");
        synchronized(LOCK){Registration r=new Registration(executor,observer);REGISTRATIONS.add(r);r.bind(source);return r;}
    }
    public static void addFolderGrant(String uri,int flags){
        NotesSource active; synchronized(LOCK){active=source;}
        if(active==null)throw new IllegalStateException("Notes access is unavailable until HomeHost signs in.");
        active.addFolderGrant(uri,flags);
    }
    public static void refresh(){NotesSource active;synchronized(LOCK){active=source;}if(active!=null)active.refresh();}
    public static void readNote(String id,Executor executor,NotesSource.ReadCallback callback){
        NotesSource active;synchronized(LOCK){active=source;}
        if(active==null){executor.execute(()->callback.onError("Notes access is unavailable."));return;}
        active.readNote(id,executor,callback);
    }
    private static final class Registration implements NotesSource.Subscription{
        final Executor executor;final NotesSource.Observer observer;NotesSource.Subscription delegate;boolean disposed;
        Registration(Executor e,NotesSource.Observer o){executor=e;observer=o;}
        void bind(NotesSource next){
            if(disposed)return;NotesSource.Subscription old=delegate;delegate=null;if(old!=null)old.close();
            if(next==null){NotesSnapshot s=NotesSnapshot.unavailable("The Notes source is not installed or signed out.");executor.execute(()->deliver(s));}
            else delegate=next.observe(executor,this::deliver);
        }
        void deliver(NotesSnapshot s){if(!disposed)observer.onSnapshot(s);}
        @Override public void close(){
            NotesSource.Subscription old;
            synchronized(LOCK){if(disposed)return;disposed=true;REGISTRATIONS.remove(this);old=delegate;delegate=null;}
            if(old!=null)old.close();
        }
    }
}
