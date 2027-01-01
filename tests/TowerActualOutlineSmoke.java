package uk.bendiebuildstudios.partygames;
public final class TowerActualOutlineSmoke {
    public static void main(String[] args){
        boolean[] donut={true,true,true,true,false,true,true,true,true};
        var edges=TowerProjectionFit.outerEdges(donut,3,3);
        if(edges.size()!=12)throw new AssertionError("Interior hole should not add edges: "+edges.size());
        boolean[] connected=new boolean[10*10];for(int y=0;y<10;y++)for(int x=2;x<8;x++)connected[y*10+x]=true;
        if(!TowerProjectionFit.credibleExtension(connected,10,10,3))throw new AssertionError("Connected lower facade rejected.");
        boolean[] disconnected=connected.clone();for(int x=0;x<10;x++)disconnected[2*10+x]=false;
        if(TowerProjectionFit.credibleExtension(disconnected,10,10,3))throw new AssertionError("Disconnected scene accepted.");
        System.out.println("Tower actual outline smoke passed");
    }
}
