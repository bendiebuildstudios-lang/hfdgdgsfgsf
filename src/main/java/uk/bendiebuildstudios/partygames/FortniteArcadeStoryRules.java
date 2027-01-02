package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Local executable state for the restaurant and office arcade cabinets. */
final class FortniteArcadeStoryRules {
    private FortniteArcadeStoryRules(){}
    static final String[] TOPPINGS={"PEPPERONI","MUSHROOM","OLIVE","ONION","PEPPER","SAUSAGE"};
    static final String[] ZONES={"WHOLE","LEFT","RIGHT","TOP","BOTTOM"};
    static final String[] BREADS={"WHITE","ITALIAN","WHEAT","HERB"};
    static final String[] SUBS={"HAM","TURKEY","CHEESE","LETTUCE","TOMATO","ONION","MAYO","MUSTARD"};
    static final String[] BURGER={"BUN","PATTY","CHEESE","LETTUCE","PICKLE","KETCHUP","TOP BUN"};
    static final String[] CUSTOMERS={"ROY","SUE","MATT","NINA","JO","RORY","BARRY","EMMA","JAMIE"};
    static final String[] ANIMATRONICS={"FREDDY","BONNIE","CHICA","FOXY","GOLDEN FREDDY","MANGLE","PUPPET","ENDO","CUPCAKE"};
    enum Kitchen {PIZZA,SANDWICH,BURGER,TACO,SALAD,BEANS,BLENDEE,SNACK,PIZZARITO}
    record Order(Kitchen kitchen,List<String> ingredients,int cook,int cuts,String extra,int price,String customer){}
    record Result(int grade,int tips,String message){}
    static final class Food {
        final Random random;final int id;int restaurant,night=1,customerIndex,served,score,tips,patience=100,age,phase,zone,cuts,chosenPrice;
        int cookTicks=-1,cookedTicks=-1,grillTicks=-1,fryTicks=-1,drinkFill,pattyDone;
        boolean ticketVisible,asked,upsellAccepted,upsellDecided,tipRequested,boxed,opened,wrapped,friesBoxed,drinkLid,shiftOver,scare,scarePending;
        int reactionTicks=0;String message="",selectedIngredient="";Order order;
        final ArrayList<String> ingredients=new ArrayList<>(),tray=new ArrayList<>();
        Food(int id,long seed){this.id=id;random=new Random(seed);}
        boolean drive(){return id==62;}
        boolean memory(){return id==64;}
        boolean checkout(){return id==61||id==64;}
        int limit(){return drive()?night==6?99:4+night:6+restaurant;}
        void start(int restaurant,int night){
            this.restaurant=restaurant;this.night=night;customerIndex=served=score=tips=0;shiftOver=scare=scarePending=false;
            nextCustomer();
        }
        void nextCustomer(){
            customerIndex++;age=0;patience=100;phase=0;zone=0;cuts=0;chosenPrice=0;cookTicks=cookedTicks=grillTicks=fryTicks=-1;drinkFill=pattyDone=0;
            ticketVisible=!checkout();asked=!checkout();upsellAccepted=upsellDecided=tipRequested=boxed=opened=wrapped=friesBoxed=drinkLid=false;
            selectedIngredient="";ingredients.clear();tray.clear();
            var kitchen=drive()?driveKitchen():restaurant==1?Kitchen.SANDWICH:restaurant==2?Kitchen.BURGER:Kitchen.PIZZA;
            var wanted=new ArrayList<String>();int cook=0,cut=0;
            switch(kitchen){
                case PIZZA->{wanted.add("SAUCE");wanted.add("CHEESE");int n=drive()?Math.min(3,1+night/2):2;var used=new HashSet<String>();while(used.size()<n){var top=TOPPINGS[random.nextInt(TOPPINGS.length)];if(used.add(top))wanted.add(top+":"+ZONES[random.nextInt(customerIndex<2?1:ZONES.length)]);}cook=4+random.nextInt(4);cut=4+2*random.nextInt(3);}
                case SANDWICH->{wanted.add(BREADS[random.nextInt(BREADS.length)]);wanted.add(random.nextBoolean()?"6 INCH":"FOOTLONG");wanted.add(random.nextBoolean()?"HAM":"TURKEY");wanted.add("CHEESE");wanted.add("LETTUCE");wanted.add(random.nextBoolean()?"TOMATO":"ONION");wanted.add(random.nextBoolean()?"MAYO":"MUSTARD");cook=3+random.nextInt(4);cut=2;}
                case BURGER->{wanted.add("BUN");wanted.add("PATTY");if(customerIndex%3==0)wanted.add("PATTY");wanted.add("CHEESE");if(random.nextBoolean())wanted.add("LETTUCE");if(random.nextBoolean())wanted.add("PICKLE");wanted.add("KETCHUP");wanted.add("TOP BUN");wanted.add("FRIES");wanted.add("FIZZY FAZ");}
                case TACO->{wanted.addAll(List.of("TORTILLA","BEANS","RICE","CORN","CHEESE"));cook=4;}
                case PIZZARITO->{wanted.addAll(List.of("TORTILLA","SAUCE","CHEESE","PEPPERONI"));cook=5;}
                case SALAD->{wanted.addAll(List.of("LETTUCE","TOMATO","CORN","DRESSING"));}
                case BEANS->{wanted.addAll(List.of("BEANS","RICE","CORN"));cook=4;}
                case BLENDEE->{wanted.addAll(List.of("ICE","MILK",random.nextBoolean()?"BERRY":"CHOCOLATE"));cook=3;}
                case SNACK->{wanted.addAll(List.of(random.nextBoolean()?"POPCORN":"FROZEN BITES","FIZZY FAZ"));cook=4;}
            }
            String extra=checkout()||drive()&&night>1?List.of("COOKIE","FIZZY FAZ","POPCORN","SIDE SALAD").get(random.nextInt(4)):"";
            String person=drive()?ANIMATRONICS[(customerIndex+night-2)%ANIMATRONICS.length]:CUSTOMERS[random.nextInt(CUSTOMERS.length)];
            order=new Order(kitchen,List.copyOf(wanted),cook,cut,extra,4+wanted.size()+cook/2,person);
            message=checkout()?"Greet "+person+" to hear the order.":person+" is ready to order.";
        }
        private Kitchen driveKitchen(){if(customerIndex==1||night==1)return Kitchen.PIZZA;Kitchen[] types={Kitchen.PIZZA,Kitchen.PIZZARITO,Kitchen.BEANS,Kitchen.SALAD,Kitchen.SNACK,Kitchen.BLENDEE,Kitchen.TACO,Kitchen.BURGER};return types[random.nextInt(Math.min(types.length,night+2))];}
        void greet(){asked=true;ticketVisible=true;message=order.customer()+": "+ticket();}
        String ticket(){return String.join(" + ",order.ingredients())+(order.cook()>0?" | "+order.cook()+"s cook":"")+(order.cuts()>0?" | "+order.cuts()+" cuts":"");}
        void repeat(){if(!asked){greet();return;}ticketVisible=true;patience=Math.max(0,patience-4);message=order.customer()+": "+ticket();}
        void beginPrep(){if(!asked){greet();return;}phase=1;if(memory())ticketVisible=false;}
        void add(String item){
            if(!asked||shiftOver||scare||scarePending)return;
            if(order.kitchen()==Kitchen.PIZZA&&Arrays.asList(TOPPINGS).contains(item))item=item+":"+ZONES[zone];
            if(order.kitchen()==Kitchen.BURGER&&item.equals("PATTY")){if(pattyDone<=0){message="Cook and collect a patty first.";return;}pattyDone--;}
            if(item.equals("FRIES")&&!friesBoxed){message="Fry, collect and box the fries first.";return;}
            if(item.equals("FIZZY FAZ")&&!drinkLid){message="Fill and lid the drink first.";return;}
            if(ingredients.size()>=40){message="Tray is full. Clear to restart this order.";return;}
            if(order.kitchen()==Kitchen.SANDWICH&&(Arrays.asList(SUBS).contains(item))&&!opened){message="Open the bread first.";return;}
            ingredients.add(item);message="Added "+item;phase=1;if(memory())ticketVisible=false;
        }
        void clear(){ingredients.clear();tray.clear();cookTicks=cookedTicks=grillTicks=fryTicks=-1;cuts=pattyDone=drinkFill=0;opened=wrapped=boxed=friesBoxed=drinkLid=false;message="Fresh order started.";}
        void heat(){if(cookTicks<0&&cookedTicks<0&&!ingredients.isEmpty()){cookTicks=0;phase=2;message="Cooking… remove at the green READY mark.";}}
        void take(){if(cookTicks>=0){cookedTicks=cookTicks;cookTicks=-1;phase=3;message="Removed at "+(cookedTicks/20)+"s.";}}
        void cut(int count){if(order.cuts()==0||cookedTicks<0){message="Cook first.";return;}cuts=count;phase=3;message="Cut into "+count+" pieces.";}
        void pack(){if(order.cook()>0&&cookedTicks<0){message="Remove the food from the appliance first.";return;}boxed=true;wrapped=true;tray.add(order.kitchen().name());message="Packed on tray.";}
        void grill(){if(grillTicks<0){grillTicks=0;message="Patty on grill.";}}
        void takePatty(){if(grillTicks>=0){if(grillTicks>=65&&grillTicks<=125){pattyDone++;message="Cooked patty ready."; }else message="Patty burned or undercooked.";grillTicks=-1;}}
        void fry(){if(fryTicks<0){fryTicks=0;message="Fries in fryer.";}}
        void boxFries(){if(fryTicks>=60&&fryTicks<=125){friesBoxed=true;fryTicks=-1;message="Fries boxed.";add("FRIES");}else message="Wait until fries are READY.";}
        void fill(){drinkFill=Math.min(100,drinkFill+25);message="Drink "+drinkFill+"% full.";}
        void lid(){if(drinkFill==100&&!drinkLid){drinkLid=true;add("FIZZY FAZ");}else message="Fill the cup first.";}
        void upsell(boolean yes){if(upsellDecided||order.extra().isBlank())return;upsellAccepted=yes&&random.nextInt(4)!=0;upsellDecided=true;message=upsellAccepted?"Customer accepted "+order.extra()+". Pack it.":yes?"Customer declined extras.":"No upsell offered.";}
        void extra(){if(!upsellAccepted){message="No extra was requested.";return;}if(!tray.contains(order.extra()))tray.add(order.extra());message="Packed extra "+order.extra()+".";}
        void askTip(){if(tipRequested){message="Already asked about a tip.";return;}tipRequested=true;message=order.customer()+": I'll decide after tasting it.";}
        int due(){return order.price()+(upsellAccepted?2:0);}
        Result serve(){
            if(shiftOver||scare||scarePending)return null;
            if(!asked){greet();return null;}
            if(checkout()&&chosenPrice!=due()){patience=Math.max(0,patience-8);message="Incorrect checkout total. Please try again.";return null;}
            var expected=new ArrayList<>(order.ingredients());var actual=new ArrayList<>(ingredients);
            int matches=0;for(var item:actual)if(expected.remove(item))matches++;
            int grade=(int)(65d*matches/Math.max(1,order.ingredients().size()));
            grade-=Math.max(0,actual.size()-matches)*7;
            if(order.cook()==0||cookedTicks>=0&&Math.abs(cookedTicks-order.cook()*20)<=26)grade+=15;
            if(order.cuts()==0||cuts==order.cuts())grade+=10;
            if(boxed||wrapped)grade+=10;
            if(upsellAccepted&&!tray.contains(order.extra()))grade-=15;
            grade=Math.max(0,Math.min(100,grade-(100-patience)/4));
            boolean cookingOk=order.cook()==0||cookedTicks>=0&&Math.abs(cookedTicks-order.cook()*20)<=26;
            boolean exact=matches==order.ingredients().size()&&actual.size()==matches&&cookingOk&&(order.cuts()==0||cuts==order.cuts())&&(boxed||wrapped)&&(!upsellAccepted||tray.contains(order.extra()));
            if(drive()&&(!exact||grade<65)){scarePending=true;reactionTicks=18;message=order.customer()+" is angry…";return new Result(grade,0,message);}
            int tip=grade>=90?3:grade>=75?1:0;if(tipRequested&&grade>=85&&patience>40)tip++;tips+=tip;score+=grade;served++;
            String result=(grade>=80?"GREAT ORDER":"ORDER NEEDS WORK")+" • "+grade+"% • tip $"+tip;
            if(served>=limit()){shiftOver=true;message=result;return new Result(grade,tip,result);}
            nextCustomer();message=result;return new Result(grade,tip,result);
        }
        void tick(){
            if(shiftOver||scare)return;
            if(scarePending){if(--reactionTicks<=0){scarePending=false;scare=true;}return;}
            age++;if(cookTicks>=0)cookTicks++;if(grillTicks>=0)grillTicks++;if(fryTicks>=0)fryTicks++;
            if(age%(drive()?Math.max(8,26-night*2):40)==0)patience--;
            if(patience<=0){if(drive()){scarePending=true;reactionTicks=18;message=order.customer()+" has lost patience…";}else{served++;if(served>=limit()){shiftOver=true;message="Shift closed.";}else{nextCustomer();message="Customer left. Next order.";}}}
        }
    }
    static final String[] CAMS={"SHOW STAGE","DINING AREA","PIRATE COVE","WEST HALL","EAST HALL","BACKSTAGE","KITCHEN","SUPPLY CLOSET","WEST CORNER","EAST CORNER"};
    static final class Office {
        final Random random;int night,tick,power=10000,camera,scareEnemy=-1;
        int[] distance={0,0,0,0};boolean leftDoor,rightDoor,leftLight,rightLight,monitor,won,lost;
        Office(long seed){random=new Random(seed);}
        void start(int n){night=n;tick=0;power=10000;camera=0;scareEnemy=-1;Arrays.fill(distance,0);leftDoor=rightDoor=leftLight=rightLight=monitor=won=lost=false;}
        int usage(){return 1+(leftDoor?1:0)+(rightDoor?1:0)+(leftLight?1:0)+(rightLight?1:0)+(monitor?1:0);}
        int hour(){return Math.min(6,tick/300);}
        int powerPercent(){return Math.max(0,power/100);}
        int cameraFor(int n){int d=distance[n];return d==0?(n==3?2:0):d==1?(n==3?2:1):d==2?(n%2==0?3:4):d==3?(n%2==0?8:9):-1;}
        boolean nearSide(boolean left){for(int i=0;i<distance.length;i++)if((i%2==0)==left&&distance[i]>=4)return true;return false;}
        void tick(){
            if(won||lost)return;tick++;if(tick>=1800){won=true;return;}
            if(power>0)power=Math.max(0,power-usage()*2);
            else{leftDoor=rightDoor=leftLight=rightLight=monitor=false;if(tick%100==0&&random.nextInt(3)==0){lost=true;scareEnemy=0;}return;}
            int every=Math.max(28,75-night*7);
            if(tick%every==0){
                for(int i=0;i<distance.length;i++){
                    if(distance[i]>=4){
                        if(i%2==0?leftDoor:rightDoor){distance[i]=Math.max(0,distance[i]-2);}else{lost=true;scareEnemy=i;return;}
                    }else if(!(monitor&&camera==cameraFor(i))&&random.nextInt(9)<night+2)distance[i]++;
                }
            }
        }
    }
}
