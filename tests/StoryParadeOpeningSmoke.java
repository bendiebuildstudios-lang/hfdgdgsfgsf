package uk.bendiebuildstudios.partygames;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
/** Source entry and native texture validity smoke (full rendering remains in Minecraft). */
final class StoryParadeOpeningSmoke {
    private static void need(boolean x,String why){if(!x)throw new AssertionError(why);}
    public static void main(String[]args)throws Exception{
        String root="src/main/java/uk/bendiebuildstudios/partygames/";
        String source=Files.readString(Path.of(root+"StoryParadeOpening.java"));
        for(String scene:new String[]{"case 0->opening","case 1->cruella","case 2->wedding","case 3->palace","case 4->hook","case 5->queen","case 6->woodland","case 7->{foxTail","case 8->facilier"})need(source.contains(scene),"Missing scene "+scene);
        for(String cue:new String[]{"story_pocahontas","story_mulan","story_kristoff","story_jiminy","story_ursula","story_eric","story_jafar","story_jasmine","story_genie","story_tink","story_evilqueen","story_robinhood","story_facilier","mr_incredible","avatar.isPassenger=riding","THE QUEEN","IS FAIREST","OF THEM ALL","6000+index*1600L","t<17400","PartyParade.renderActor","PartyParade.draw(ctx,stack,p,boxes)"})need(source.contains(cue),"Missing story motif "+cue);
        need(!source.contains("System.nanoTime()")&&!source.contains("sendPacket(")&&!source.contains("setBlock(")&&!source.contains("addFreshEntity("),"Local deterministic visuals only");
        for(String role:new String[]{"pocahontas","mulan","kristoff","jiminy","cruella","ursula","eric","jafar","jasmine","genie","evilqueen","snowwhite","facilier","robinhood","tink"}){
            var file=Path.of("src/main/resources/assets/partygames/textures/entity/parade/story_"+role+".png").toFile();
            var skin=ImageIO.read(file);need(skin!=null&&skin.getWidth()==64&&skin.getHeight()==64,"64x64 UV skin "+role);
            int visible=0;for(int y=0;y<64;y++)for(int x=0;x<64;x++)if((skin.getRGB(x,y)>>>24)>0)visible++;
            need(visible>1400&&visible<4096,"Properly populated UV and transparent unused areas: "+role);
        }
        System.out.println("Opening parade: nine scene entries, visual motifs and 15 native skins verified.");
    }
}
