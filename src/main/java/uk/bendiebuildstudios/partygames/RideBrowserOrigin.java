package uk.bendiebuildstudios.partygames;

import java.lang.ref.WeakReference;

/** Per-client menu return state; never saved to disk or transmitted to another player. */
record RideBrowserOrigin(Layout layout,boolean disney,String songId,String query,int scroll,boolean shared,WeakReference<Object> world) {
    enum Layout { LIST,COVERS,STACK }
    RideBrowserOrigin {
        if(layout==null)layout=Layout.LIST;
        if(songId==null)songId="";
        if(query==null)query="";
        scroll=Math.max(0,scroll);
    }
    static RideBrowserOrigin pending(Layout layout,boolean disney,String songId,String query,int scroll,boolean shared){
        return new RideBrowserOrigin(layout,disney,songId,query,scroll,shared,null);
    }
    static RideBrowserOrigin bind(RideBrowserOrigin pending,String installedId,Object world){
        if(pending==null||world==null||pending.songId.isBlank()||!pending.songId.equals(installedId))return null;
        return new RideBrowserOrigin(pending.layout,pending.disney,pending.songId,pending.query,pending.scroll,pending.shared,new WeakReference<>(world));
    }
    boolean validIn(Object current){return current!=null&&world!=null&&world.get()==current;}
}
