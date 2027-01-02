package uk.bendiebuildstudios.partygames;

import java.util.Random;

/** Local task interaction state. The screen alone submits completion through the
 * existing host-validated task interface; this class never accesses the network. */
final class AmongTaskPuzzle {
    enum Kind {
        WIRES("Fix Wiring"), CARD("Swipe Card"), DATA("Download Data"), POWER("Divert Power"), FUEL("Fuel Engines"), REACTOR("Start Reactor");
        final String title;Kind(String title){this.title=title;}
    }
    enum Result {NONE,PROGRESS,COMPLETE,WRONG,TOO_FAST,TOO_SLOW,INCOMPLETE}
    static final int DATA_TICKS=160,FUEL_TICKS=65,FLASH_TICKS=18,FLASH_ON=11,FLASH_DELAY=8;
    static final long SWIPE_MIN_MS=320,SWIPE_MAX_MS=1100;
    final Kind kind;
    final int[] right=new int[]{0,1,2,3},sequence=new int[5];
    final int powerTarget;
    int wires,wireStart=-1,cardStage,dataTicks,powerStage,powerActive=-1,fuelStage,fuelTicks,reactorLength=1,reactorInput,reactorClock;
    boolean swipe,swipeBack,download,fuelHeld,complete;
    long swipeStart;
    float swipePosition,swipeMax,powerPosition;
    AmongTaskPuzzle(int kind,Random random){
        this.kind=Kind.values()[Math.floorMod(kind,Kind.values().length)];
        for(int i=right.length-1;i>0;i--){int j=random.nextInt(i+1),a=right[i];right[i]=right[j];right[j]=a;}
        powerTarget=random.nextInt(8);
        for(int i=0;i<sequence.length;i++)sequence[i]=random.nextInt(9);
    }
    private Result finish(){if(complete)return Result.NONE;complete=true;return Result.COMPLETE;}
    private static float clamp(float n){return Math.max(0,Math.min(1,n));}
    int rightRow(int wire){for(int i=0;i<right.length;i++)if(right[i]==wire)return i;return -1;}
    boolean wireDone(int index){return index>=0&&index<4&&(wires&(1<<index))!=0;}
    boolean beginWire(int row){if(complete||kind!=Kind.WIRES||row<0||row>=4||wireDone(row))return false;wireStart=row;return true;}
    Result releaseWire(int row){if(wireStart<0)return Result.NONE;int wire=wireStart;wireStart=-1;
        if(row<0||row>=4)return Result.INCOMPLETE;if(right[row]!=wire)return Result.WRONG;
        wires|=1<<wire;return wires==15?finish():Result.PROGRESS;
    }
    boolean drawCard(){if(complete||kind!=Kind.CARD||cardStage!=0)return false;cardStage=1;return true;}
    boolean beginSwipe(long now){if(complete||kind!=Kind.CARD||cardStage!=1||swipe)return false;swipe=true;swipeStart=now;swipePosition=swipeMax=0;swipeBack=false;return true;}
    void moveSwipe(float position){if(!swipe)return;swipePosition=clamp(position);if(swipePosition<swipeMax-.20f)swipeBack=true;swipeMax=Math.max(swipeMax,swipePosition);}
    Result releaseSwipe(long now){if(!swipe)return Result.NONE;swipe=false;long elapsed=Math.max(0,now-swipeStart);boolean reached=swipePosition>=.92f&&!swipeBack;swipePosition=swipeMax=0;
        if(!reached)return Result.INCOMPLETE;if(elapsed<SWIPE_MIN_MS)return Result.TOO_FAST;if(elapsed>SWIPE_MAX_MS)return Result.TOO_SLOW;return finish();
    }
    boolean startDownload(){if(complete||kind!=Kind.DATA||download)return false;download=true;return true;}
    boolean beginPower(int channel){if(complete||kind!=Kind.POWER||powerStage!=0||channel<0||channel>=8)return false;powerActive=channel;powerPosition=0;return true;}
    void movePower(float value){if(powerActive>=0)powerPosition=clamp(value);}
    Result releasePower(){if(powerActive<0)return Result.NONE;int active=powerActive;powerActive=-1;boolean reached=powerPosition>=.90f;powerPosition=0;
        if(active!=powerTarget)return Result.WRONG;if(!reached)return Result.INCOMPLETE;powerStage=1;return Result.PROGRESS;
    }
    Result acceptPower(){return kind==Kind.POWER&&powerStage==1&&!complete?finish():Result.NONE;}
    boolean beginFuel(){if(complete||kind!=Kind.FUEL||fuelHeld)return false;fuelHeld=true;return true;}
    void releaseFuel(){fuelHeld=false;}
    int revealDuration(){return FLASH_DELAY+reactorLength*FLASH_TICKS;}
    boolean reactorRevealing(){return reactorClock<revealDuration();}
    int reactorFlash(){int elapsed=reactorClock-FLASH_DELAY;if(elapsed<0||elapsed>=reactorLength*FLASH_TICKS||elapsed%FLASH_TICKS>=FLASH_ON)return -1;return sequence[elapsed/FLASH_TICKS];}
    Result reactorPress(int cell){
        if(complete||kind!=Kind.REACTOR||reactorRevealing()||cell<0||cell>=9)return Result.NONE;
        if(cell!=sequence[reactorInput]){reactorLength=1;reactorInput=0;reactorClock=0;return Result.WRONG;}
        if(++reactorInput<reactorLength)return Result.PROGRESS;
        if(reactorLength==sequence.length)return finish();
        reactorLength++;reactorInput=0;reactorClock=0;return Result.PROGRESS;
    }
    Result tick(){
        if(complete)return Result.NONE;
        if(kind==Kind.DATA&&download){if(++dataTicks>=DATA_TICKS)return finish();}
        if(kind==Kind.FUEL&&fuelHeld&&++fuelTicks>=FUEL_TICKS){fuelHeld=false;fuelTicks=0;if(++fuelStage>=2)return finish();return Result.PROGRESS;}
        if(kind==Kind.REACTOR&&reactorRevealing())reactorClock++;
        return Result.NONE;
    }
}
