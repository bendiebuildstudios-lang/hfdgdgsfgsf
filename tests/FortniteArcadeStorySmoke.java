package uk.bendiebuildstudios.partygames;
public final class FortniteArcadeStorySmoke {
    static void check(boolean v,String why){if(!v)throw new AssertionError(why);}
    static void buildPizza(FortniteArcadeStoryRules.Food f){
        f.greet();f.beginPrep();
        for(String token:f.order.ingredients()){
            String[] split=token.split(":");
            if(split.length>1){for(int i=0;i<FortniteArcadeStoryRules.ZONES.length;i++)if(FortniteArcadeStoryRules.ZONES[i].equals(split[1]))f.zone=i;}
            f.add(split[0]);
        }
        f.heat();for(int i=0;i<f.order.cook()*20;i++)f.tick();f.take();f.cut(f.order.cuts());f.pack();
    }
    public static void main(String[] args){
        var pizza=new FortniteArcadeStoryRules.Food(44,1);pizza.start(0,1);
        buildPizza(pizza);var result=pizza.serve();
        check(result!=null&&result.grade()>=85&&pizza.served==1&&pizza.customerIndex==2,"correct pizza advances order");
        var memory=new FortniteArcadeStoryRules.Food(64,2);memory.start(0,1);memory.greet();check(memory.ticketVisible,"dialogue visible");memory.beginPrep();check(!memory.ticketVisible,"memory hides order");
        int patience=memory.patience;memory.repeat();check(memory.ticketVisible&&memory.patience==patience-4,"repeat costs patience");
        memory.clear();buildPizza(memory);check(memory.serve()==null,"checkout rejects wrong total");memory.chosenPrice=memory.due();memory.askTip();check(memory.serve()!=null&&memory.served==1,"correct total serves");
        var drive=new FortniteArcadeStoryRules.Food(62,3);drive.start(0,1);drive.serve();check(drive.scarePending&&!drive.scare,"bad order has reaction beat");for(int i=0;i<18;i++)drive.tick();check(drive.scare,"same customer scare");
        drive.start(0,1);buildPizza(drive);check(drive.serve()!=null&&!drive.scarePending&&drive.served==1,"correct drive order safe");
        var office=new FortniteArcadeStoryRules.Office(4);office.start(1);office.distance[0]=4;office.tick=75-office.night*7-1;office.leftDoor=true;office.tick();check(!office.lost&&office.distance[0]<4,"closed door blocks attacker");
        office.start(1);office.distance[0]=4;office.tick=75-office.night*7-1;office.tick();check(office.lost&&office.scareEnemy==0,"open door attack");
        office.start(1);office.tick=1799;office.tick();check(office.won&&office.hour()==6,"6AM ends shift");
        office.start(1);office.leftDoor=true;office.monitor=true;int power=office.power;office.tick();check(office.power<power&&office.usage()==3,"door and monitor drain power");
        System.out.println("Fortnite restaurant, invisible order memory, drive through and office survival smoke passed");
    }
}
