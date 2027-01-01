package uk.bendiebuildstudios.partygames;
/** Optional, bounded upper-right UV correction. Does not move geometry or invent source pixels. */
final class TowerUpperProjectionWarp {
    record Settings(double amount,double startU,double peakU,double endU,double fullUntil,double fadeUntil){
        Settings{if(!Double.isFinite(amount+startU+peakU+endU+fullUntil+fadeUntil)||amount<0||amount>.12||startU<0||peakU<=startU||endU<=peakU||endU>1||amount>=endU-peakU||fullUntil<0||fadeUntil<=fullUntil||fadeUntil>.55)throw new IllegalArgumentException("Invalid upper UV correction");}
        static Settings defaults(){return new Settings(4d/144,.25,68d/144,.72,30d/108,40d/108);}
        Settings amount(double value){return new Settings(value,startU,peakU,endU,fullUntil,fadeUntil);}
    }
    static int pixel(int pixel,int width,int height,Settings settings){
        if(settings==null||width<1||height<1)return pixel;int x=pixel%width,y=pixel/width;
        double u=x/(double)width,v=y/(double)height;
        if(u<=settings.startU()||u>=settings.endU()||v>=settings.fadeUntil())return pixel;
        double horizontal=u<=settings.peakU()?(u-settings.startU())/(settings.peakU()-settings.startU()):(settings.endU()-u)/(settings.endU()-settings.peakU());
        double vertical=v<=settings.fullUntil()?1:(settings.fadeUntil()-v)/(settings.fadeUntil()-settings.fullUntil());vertical=vertical*vertical*(3-2*vertical);
        int next=Math.max(0,Math.min(width-1,(int)Math.round(x+width*settings.amount()*horizontal*vertical)));return y*width+next;
    }
    private TowerUpperProjectionWarp(){}
}
