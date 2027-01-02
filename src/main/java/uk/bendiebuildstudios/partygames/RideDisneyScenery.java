package uk.bendiebuildstudios.partygames;

/** Hand-authored original block-scale motifs. Twelve deterministic stations per film,
 * drawn in both presentation dimensions, never touching gameplay coordinates or world blocks. */
final class RideDisneyScenery {
    private RideDisneyScenery(){}
    static int[] palette(RideScenery s){return switch(s){
        case DISNEY_STITCH->new int[]{0xff327eab,0xffeac287,0xff78974b,0xffefb455,0xff835e3e};
        case DISNEY_BIGHERO->new int[]{0xff563653,0xffee927b,0xff423f5b,0xffe85761,0xff78cbda};
        case DISNEY_CARS->new int[]{0xffa95443,0xfff2b878,0xff72483b,0xffd84b3c,0xffead4a5};
        case DISNEY_PIRATES->new int[]{0xff13263c,0xff536e7f,0xff263f45,0xffb89959,0xff644b36};
        case DISNEY_AVENGERS->new int[]{0xff101e43,0xff486d9d,0xff293b5b,0xff57cce9,0xff9caabb};
        case DISNEY_TOYSTORY->new int[]{0xff79b9df,0xfff6de9a,0xffa88c64,0xffd94b45,0xff406ba6};
        case DISNEY_UP->new int[]{0xff78b9d7,0xfff6d6a1,0xff6c9d62,0xffed7474,0xffb48b5e};
        case DISNEY_TANGLED->new int[]{0xff8fafd0,0xffe8cdad,0xff5a925a,0xffffd176,0xff8b5d9d};
        default->throw new IllegalArgumentException("Not a collection film");
    };}
    private static final int WHITE=0xffe9e7dc,INK=0xff242c35,LEAF=0xff44794f;
    private static final int[] BALLOONS={0xffec6268,0xffefb952,0xff76bada,0xffa77ecd,0xff6abb87};
    @FunctionalInterface private interface Shape {void b(float x,float y,float z,float w,float h,float d,int color);}
    private static void orb(Shape p,float x,float y,float z,float r,int c){for(int k=-1;k<=1;k++){float w=(float)Math.sqrt(1-k*k*.30)*r*2;p.b(x-w/2,y+k*r*.6f,z-w/2,w,r*.6f,w,c);}}
    private static void post(Shape p,float x,float h,int c){p.b(x-.1f,0,-.1f,.2f,h,.2f,c);}
    private static void arch(Shape p,int c,int trim){p.b(-1.05f,0,-.4f,.27f,2.5f,.8f,c);p.b(.78f,0,-.4f,.27f,2.5f,.8f,c);p.b(-1.05f,2.5f,-.42f,2.1f,.25f,.84f,trim);p.b(-.72f,2.75f,-.36f,1.44f,.18f,.72f,c);}
    private static void house(Shape p,int wall,int roof,int windows,float h){
        p.b(-1,0,-.7f,2,h,1.4f,wall);p.b(-1.1f,h,-.8f,2.2f,.18f,1.6f,roof);p.b(-.72f,h+.18f,-.6f,1.44f,.22f,1.2f,roof);p.b(-.36f,h+.40f,-.4f,.72f,.20f,.8f,roof);
        p.b(-.17f,0,-.73f,.34f,.87f,.08f,INK);for(int k=-1;k<=1;k+=2){p.b(k*.57f-.19f,.54f,-.75f,.38f,.42f,.08f,windows);p.b(k*.57f-.21f,.51f,-.77f,.42f,.09f,.1f,roof);}
    }
    private static void palm(Shape p,int trunk,int leaf){for(int k=0;k<4;k++)p.b(-.12f+k*.07f,k*.58f,-.13f,.24f,.6f,.26f,trunk);p.b(-1.2f,2.32f,-.18f,2.5f,.15f,.36f,leaf);p.b(.1f,2.32f,-1.1f,.36f,.15f,2.2f,leaf);p.b(-.62f,2.48f,-.62f,1.24f,.22f,1.24f,leaf);}
    /** Long axis along the virtual roadway (+/- Z), matching the track rather
     * than facing sideways across it. Headlights toward the rider (-Z). */
    private static void car(Shape p,int c,int glass){
        p.b(-.62f,.18f,-1f,1.24f,.52f,2f,c);
        p.b(-.49f,.70f,-.43f,.98f,.46f,1.10f,glass);
        p.b(-.51f,1.16f,-.45f,1.02f,.12f,1.14f,c);
        p.b(-.56f,.70f,-.93f,1.12f,.10f,.48f,c);
        p.b(-.63f,.23f,-1.035f,1.26f,.10f,.07f,0xffb6bdc3);
        p.b(-.63f,.23f,.965f,1.26f,.10f,.07f,0xffb6bdc3);
        for(int s:new int[]{-1,1})for(float z:new float[]{-.72f,.62f}){
            float x=s<0?-.70f:.50f;
            p.b(x,0,z-.21f,.20f,.45f,.42f,INK);
            p.b(s<0?-.73f:.70f,.14f,z-.10f,.05f,.20f,.20f,0xffacb5c2);
        }
        for(int s:new int[]{-1,1}){
            float xx=s<0?-.52f:.28f;
            p.b(xx,.42f,-1.04f,.24f,.16f,.08f,WHITE);
            p.b(xx,.42f,.99f,.24f,.12f,.08f,0xffa92e36);
        }
        p.b(-.45f,.76f,-.455f,.90f,.32f,.07f,0xff8ac5e2);
        p.b(-.45f,.76f,.65f,.90f,.32f,.07f,0xff769ab6);
    }
    private static void tower(Shape p,int c,int window,int n){float h=2.3f+(n%4)*.45f;p.b(-.76f,0,-.68f,1.52f,h,1.36f,c);p.b(-.57f,h,-.57f,1.14f,.32f,1.14f,c);for(int k=0;k<4;k++)for(int j=-1;j<=1;j++)p.b(j*.43f-.12f,.36f+k*(h-.46f)/4,-.70f,.24f,.14f,.06f,window);}
    private static void crates(Shape p,int c,int trim,int n){for(int k=0;k<3;k++){float x=(k-1)*.65f,h=.46f+(k+n)%3*.28f;p.b(x-.3f,0,-.36f,.6f,h,.72f,c);p.b(x-.31f,h,-.37f,.62f,.07f,.74f,trim);p.b(x-.30f,.1f,-.39f,.6f,.08f,.07f,trim);}}
    private static void ship(Shape p,int wood,int cloth,int n){p.b(-1.25f,.15f,-.6f,2.5f,.35f,1.2f,wood);p.b(-1.08f,.50f,-.65f,2.16f,.27f,1.3f,wood);p.b(-.95f,.77f,-.54f,1.9f,.12f,1.08f,0xffc29b62);post(p,0,3.15f,wood);p.b(-.92f,1.50f,-.12f,1.84f,1.35f,.24f,cloth);p.b(-.73f,2.85f,-.12f,1.46f,.17f,.24f,cloth);p.b(.03f,3.02f,-.08f,.55f,.25f,.08f,INK);if(n%2==0){post(p,.78f,2.45f,wood);p.b(.4f,1.25f,-.13f,.76f,.75f,.22f,cloth);}}
    private static void balloons(Shape p,int n){house(p,0xffd0a46d,0xff916d60,0xff75b7c8,.85f);for(int k=0;k<5;k++){float x=(k-2)*.37f,y=2.4f+(k%2)*.37f,z=(k%3-.9f)*.36f;p.b(x-.025f,1.45f,z,.05f,y-1.45f,.05f,WHITE);orb(p,x,y,z,.32f,BALLOONS[(k+n)%5]);}}
    private static void panel(Shape p,int frame,int glow,int n){p.b(-1.03f,.12f,-.22f,2.06f,2.05f,.44f,frame);for(int j=0;j<4;j++)p.b(-.78f,.40f+j*.42f,-.25f,1.56f,.08f,.07f,glow);if(n%2==0)orb(p,0,2.7f,0,.30f,glow);}
    private static void motif(RideScenery theme,Shape p,int n){
        int[] c=palette(theme);int shade=c[2],a=c[3],b=c[4];
        switch(theme){
            case DISNEY_STITCH->{switch(n){case 0,7->palm(p,b,LEAF);case 1->house(p,0xffd7b578,0xff8f554a,0xff69a8bd,1.25f);case 2,8->{p.b(-1.2f,0,-.75f,2.4f,.12f,1.5f,0xff4fa0bf);for(int k=0;k<4;k++)p.b(-1.14f,k*.11f,-.70f+k*.13f,2.28f,.17f,.18f,0xff77c6d7);p.b(-.88f,.47f,-.33f,1.76f,.13f,.66f,a);}case 3->{palm(p,b,LEAF);orb(p,.3f,2.1f,0,.22f,0xff8f653f);}case 4->{arch(p,b,a);for(int j=-1;j<=1;j++)orb(p,j*.56f,2.69f,-.3f,.19f,BALLOONS[(j+6)%5]);}case 5,10->crates(p,b,a,n);case 6->{p.b(-1.1f,0,-.7f,2.2f,.28f,1.4f,shade);orb(p,0,.70f,0,.72f,0xff3989cf);orb(p,-.68f,.95f,0,.32f,0xff86c4ef);orb(p,.68f,.95f,0,.32f,0xff86c4ef);}case 9->house(p,0xffe4c287,LEAF,0xff549bad,1.1f);default->{post(p,-.65f,1.85f,b);post(p,.65f,1.85f,b);p.b(-.85f,1.75f,-.1f,1.7f,.4f,.2f,a);p.b(-.7f,.3f,-.55f,1.4f,.16f,1.1f,WHITE);}}}
            case DISNEY_BIGHERO->{switch(n){case 0,7->tower(p,shade,b,n);case 1,9->arch(p,0xffb7374a,WHITE);case 2->car(p,a,0xff83b8ce);case 3->{orb(p,0,.82f,0,.72f,WHITE);orb(p,0,1.68f,0,.43f,WHITE);p.b(-.24f,1.67f,-.42f,.48f,.05f,.09f,INK);}case 4->panel(p,shade,b,n);case 5->house(p,0xffa46c62,0xff99394d,0xff83b8ce,1.6f);case 6,10->{for(int j=-1;j<=1;j++){post(p,j*.62f,2.2f,0xff6e4652);orb(p,j*.62f,2.2f,0,.24f,a);}}case 8->tower(p,0xff705a71,a,n);default->{arch(p,shade,b);p.b(-.8f,1.85f,-.43f,1.6f,.10f,.10f,a);}}}
            case DISNEY_CARS->{switch(n){case 0,6,10->car(p,n==6?0xff6aa7bd:a,0xff8c9dab);case 1,7->{for(int j=0;j<4;j++){float w=2.15f-j*.39f;p.b(-w/2,j*.58f,-.66f,w,.58f,1.32f,j%2==0?0xffaa694d:0xff8d5340);}}case 2->house(p,0xffd39f66,0xffb3423f,0xff83bbc6,1.3f);case 3->{post(p,0,2.3f,INK);p.b(-.55f,1.9f,-.12f,1.1f,.56f,.24f,a);for(int j=-1;j<=1;j++)p.b(j*.3f-.07f,2.05f,-.14f,.14f,.17f,.06f,WHITE);}case 4->crates(p,shade,b,n);case 5->{for(int j=0;j<3;j++){post(p,j*.7f-.7f,1.8f,INK);p.b(j*.7f-.93f,1.75f,-.1f,.46f,.32f,.2f,j==1?a:WHITE);}}case 8->arch(p,shade,b);case 9->{p.b(-.8f,0,-.2f,1.6f,1.9f,.4f,a);for(int j=-1;j<=1;j++)for(int k=0;k<3;k++)if((j+k)%2==0)p.b(j*.48f-.20f,.3f+k*.47f,-.23f,.4f,.4f,.06f,WHITE);}default->car(p,0xffa4b96d,0xff82a7b7);}}
            case DISNEY_PIRATES->{switch(n){case 0,6->ship(p,b,0xffd7c7a2,n);case 1,8->crates(p,b,a,n);case 2->arch(p,0xff586063,a);case 3,10->{p.b(-1.05f,0,-.7f,2.1f,.10f,1.4f,0xff385d6c);for(int j=-1;j<=1;j++){post(p,j*.8f,1.35f,b);p.b(j*.8f-.11f,1.25f,-.14f,.22f,.32f,.28f,a);}p.b(-1.15f,.65f,-.12f,2.3f,.13f,.24f,b);}case 4->{p.b(-.75f,0,-.52f,1.5f,.75f,1.04f,b);p.b(-.79f,.75f,-.55f,1.58f,.18f,1.10f,a);p.b(-.12f,.3f,-.58f,.24f,.23f,.08f,a);}case 5,9->house(p,0xff696a60,b,0xffcbb779,1.4f);case 7->{orb(p,0,.6f,0,.59f,0xffcdbb99);p.b(-.37f,.27f,-.55f,.22f,.22f,.08f,INK);p.b(.15f,.27f,-.55f,.22f,.22f,.08f,INK);p.b(-.18f,0,-.40f,.36f,.26f,.19f,0xffcdbb99);}default->ship(p,0xff55483d,0xff8a9294,n);}}
            case DISNEY_AVENGERS->{switch(n){case 0,7->tower(p,shade,a,n);case 1,9->panel(p,b,a,n);case 2->{orb(p,0,1.45f,0,.86f,b);orb(p,0,1.45f,-.57f,.48f,a);orb(p,0,1.45f,-.89f,.22f,WHITE);p.b(-.62f,0,-.48f,1.24f,.38f,.96f,shade);}case 3->arch(p,shade,a);case 4->car(p,shade,b);case 5,10->crates(p,shade,b,n);case 6->{for(int k=0;k<4;k++){float w=2-k*.35f;p.b(-w/2,k*.52f,-.57f,w,.52f,1.14f,b);p.b(-w/2,k*.52f+.20f,-.60f,w,.08f,.06f,a);}}case 8->tower(p,0xff4d4d71,WHITE,n);default->{post(p,-.7f,2.65f,b);post(p,.7f,2.65f,b);p.b(-.82f,2.52f,-.22f,1.64f,.23f,.44f,shade);orb(p,0,2.19f,0,.33f,a);}}}
            case DISNEY_UP->{switch(n){case 0,6->balloons(p,n);case 1,7->{post(p,0,1.95f,b);orb(p,0,2.0f,0,.9f,LEAF);orb(p,.7f,1.75f,0,.53f,0xff7ea454);}case 2->house(p,0xffe4c88f,0xff925e69,0xff6eb6d6,1.35f);case 3,9->{for(int j=0;j<3;j++){float w=2.15f-j*.45f;p.b(-w/2,j*.48f,-.7f,w,.48f,1.4f,0xff76916f);}p.b(-.16f,.05f,-.73f,.32f,1.38f,.08f,0xff83c6d2);}case 4->crates(p,b,WHITE,n);case 5->{for(int j=-1;j<=1;j++){post(p,j*.66f,.8f,LEAF);orb(p,j*.66f,.8f,0,.28f,BALLOONS[(j+6)%5]);}}case 8->arch(p,b,WHITE);case 10->{post(p,0,2.5f,b);for(int j=0;j<3;j++)orb(p,(j-1)*.55f,2.5f+(j%2)*.4f,0,.4f,BALLOONS[(j+n)%5]);}default->house(p,0xffd2ad79,0xff776e9c,0xffa2cce0,1.15f);}}
            case DISNEY_TOYSTORY->{switch(n){
                case 0,6->{for(int j=0;j<3;j++){float x=(j-1)*.72f,h=.6f+(j+n)%3*.34f;int q=BALLOONS[(n+j)%5];p.b(x-.34f,0,-.34f,.68f,h,.68f,q);p.b(x-.24f,.19f,-.36f,.48f,.09f,.06f,WHITE);p.b(x-.06f,.10f,-.37f,.12f,.46f,.07f,WHITE);}}
                case 1->{house(p,0xffe4b967,0xffd44947,0xff80b6d5,1.2f);}
                case 2,8->{car(p,n==2?0xffce4639:0xff54a2c7,0xffd1e5df);p.b(-.15f,1.27f,-.12f,.30f,.35f,.24f,WHITE);}
                case 3->{orb(p,0,.70f,0,.68f,0xffe7b843);p.b(-.40f,.64f,-.65f,.8f,.16f,.09f,a);p.b(-.08f,.30f,-.66f,.16f,.8f,.09f,a);}
                case 4->{arch(p,b,a);for(int j=-1;j<=1;j++)p.b(j*.55f-.19f,2.70f,-.35f,.38f,.25f,.70f,BALLOONS[(j+5)%5]);}
                case 5,10->{crates(p,n==5?b:a,WHITE,n);}
                case 7->{p.b(-.85f,0,-.6f,1.7f,.26f,1.2f,b);p.b(-.56f,.26f,-.43f,1.12f,.65f,.86f,0xffa1c847);orb(p,0,1.26f,0,.54f,0xff91b43d);p.b(-.31f,1.30f,-.51f,.62f,.12f,.08f,WHITE);for(int j=-1;j<=1;j++)p.b(j*.22f-.04f,1.30f,-.54f,.08f,.12f,.06f,INK);}
                case 9->{post(p,0,2.22f,b);orb(p,0,2.2f,0,.73f,0xffe7d2a4);p.b(-.73f,2.5f,-.2f,1.46f,.19f,.4f,a);p.b(-.40f,2.68f,-.24f,.8f,.25f,.48f,a);}
                default->{p.b(-1.05f,0,-.56f,2.1f,.84f,1.12f,0xffb87a4b);for(int j=-1;j<=1;j++)orb(p,j*.55f,.98f,0,.30f,BALLOONS[(j+7)%5]);}
            }}
            case DISNEY_TANGLED->{switch(n%4){
                case 0->house(p,0xffe7c48c,0xff78598c,0xffffd176,1.12f+n*.05f);
                case 1->tower(p,0xffb5a28a,0xff81618e,n);
                case 2->{arch(p,0xffa8845b,0xffffd176);orb(p,.25f,2.1f+n*.035f,0,.22f,0xfff6b951);}
                default->{post(p,0,1.8f+n*.04f,0xff956740);orb(p,0,1.7f+n*.04f,0,.53f,0xff66975d);orb(p,.55f,1.45f,0,.24f,0xffffd176);}
            }}
            default->{}
        }
    }
    static void motif3D(RideScenery s,RideScenery3D.Boxes p,float x,float z,int variant){motif(s,(a,b,c,w,h,d,col)->p.add(x+a,-1.64f+b,z+c,w,h,d,col),variant);}
    static void motif2D(RideScenery s,RideScenery.Paint p,int x,int y,int scale,int variant){motif(s,(a,b,c,w,h,d,col)->{int px=x+Math.round(a*scale*.72f),py=y-Math.round((b+h)*scale*.57f),ww=Math.max(1,Math.round(w*scale*.72f)),hh=Math.max(1,Math.round(h*scale*.57f));p.rect(px,py,ww,hh,col);},variant);}
    static void distant3D(RideScenery s,RideScenery3D.Boxes p){int[] c=palette(s);for(int j=0;j<8;j++){float x=(j<4?-1:1)*(4.2f+(j%4)*1.4f);float z=36f+(j%3)*2.4f;motif3D(s,p,x,z,(j*3+4)%12);}}
}
