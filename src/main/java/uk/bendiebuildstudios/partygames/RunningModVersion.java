package uk.bendiebuildstudios.partygames;

/** The JAR's Fabric metadata is the source of truth, never a manually incremented constant. */
record RunningModVersion(String full,String base,int build){
    static RunningModVersion parse(String value){
        String full=value==null?"":value.trim();
        if(full.isEmpty()||full.equals("${version}")||full.length()>100)full="unknown";
        int plus=full.lastIndexOf('+');
        if(plus<1||plus==full.length()-1)return new RunningModVersion(full,full,-1);
        String base=full.substring(0,plus),suffix=full.substring(plus+1);
        int build=-1;
        if(suffix.matches("[0-9]{1,10}"))try{build=Integer.parseInt(suffix);}catch(NumberFormatException ignored){}
        return new RunningModVersion(full,base,build);
    }
    String buildLabel(){return build>=0?Integer.toString(build):"unknown";}
    String display(){return full+" (build "+buildLabel()+")";}
}
