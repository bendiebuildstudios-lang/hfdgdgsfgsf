package uk.bendiebuildstudios.partygames;
public final class RideDisneySmoke {
    private static void need(boolean v){if(!v)throw new AssertionError("Disney collection invariant");}
    public static void main(String[] args){
        String[] ids={"bs_11505","bs_6307","bs_119ed","bs_19605","bs_1b6c2","bs_3f8b8","bs_42673","bs_592","bs_1b51","bs_525b","bs_139b"};
        RideScenery[] expected={RideScenery.DISNEY_BIGHERO,RideScenery.DISNEY_BIGHERO,RideScenery.DISNEY_CARS,RideScenery.DISNEY_STITCH,RideScenery.DISNEY_PIRATES,RideScenery.DEADPOOL,RideScenery.DISNEY_AVENGERS,RideScenery.DISNEY_AVENGERS,RideScenery.DISNEY_TOYSTORY,RideScenery.DISNEY_TOYSTORY,RideScenery.DISNEY_TANGLED};
        for(int i=0;i<ids.length;i++)need(RideDisneyCollection.theme(ids[i],"","")==expected[i]);
        need(RideDisneyCollection.theme("bs_45826","Call Me Maybe","Carly Rae Jepsen")==null);
        need(RideDisneyCollection.theme("bs_5fc1","Mine","")==null);
        need(RideDisneyCollection.theme("bs_865","All Alone on Christmas","")==null);
        need(RideDisneyCollection.theme("later","Married Life","Michael Giacchino")==RideScenery.DISNEY_UP);
        need(!RideScenery.DEADPOOL.collectionOnly()&&RideScenery.DEADPOOL.premium());
        int unique=0;
        for(var s:RideScenery.values())if(s.collectionOnly()){
            unique++;need(!RideScenery.names().contains(s.id()));need(!s.premium()&&s.extendedStations());
            java.util.Set<Long> hashes=new java.util.HashSet<>();
            for(int n=0;n<12;n++){long[] hash={1};int[] count={0};
                RideDisneyScenery.motif3D(s,(x,y,z,w,h,d,c)->{need(x>2&&x+w<6);need(w>0&&h>0&&d>0);count[0]++;hash[0]=hash[0]*31+Float.floatToIntBits(x+y+z+w+h+d)+c;},4,0,n);
                need(count[0]>0&&count[0]<60);hashes.add(hash[0]);
            }
            need(hashes.size()>=8);
            int[] total={0};RideScenery3D.draw(s,(x,y,z,w,h,d,c)->total[0]++,2341,.6);need(total[0]>0&&total[0]<1200);
            int[] rects={0};s.draw((x,y,w,h,c)->{need(w>0&&h>0);rects[0]++;},640,360,2341,.6);need(rects[0]>0&&rects[0]<2200);
        }
        need(unique==8);
        // Cars must face down the track, not across it.
        boolean[] aligned={false};
        RideDisneyScenery.motif3D(RideScenery.DISNEY_CARS,(x,y,z,w,h,d,c)->{if(c==0xffd84b3c&&h==.52f){need(d>w&&d==2f);aligned[0]=true;}},4,0,0);
        need(aligned[0]);
        int[] roadCars={0};
        for(long t=0;t<12000;t+=1000)RideScenery3D.draw(RideScenery.SUNSET,(x,y,z,w,h,d,c)->{if(c==0xffc34e62&&h==.36f){need(d>w);roadCars[0]++;}},t,.5);
        need(roadCars[0]>0);
        System.out.println("Disney film identities and bounded scenery passed.");
    }
}
