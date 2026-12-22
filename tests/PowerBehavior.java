import appeng.api.networking.energy.IEnergyGrid;
import appeng.tile.networking.TileController;
public class PowerBehavior {
    static final class Grid implements IEnergyGrid {
        boolean infinite; int calls;
        public boolean getHasInfiniteStore(){return infinite;}
        public double getEnergyDemand(double max){
            check(max==8000.0,"original query bound");
            calls++;
            return 42.5;
        }
    }
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    public static void main(String[] a) {
        var t=new TileController(); var g=new Grid(); t.proxy.grid=g;
        check(t.getFunnelPowerDemand(14)==42.5 && g.calls==1,"ordinary");
        g.infinite=true;
        double n=t.getFunnelPowerDemand(14);
        System.out.println("infinite demand="+n+" traversals="+(g.calls-1));
        check(n==0 && g.calls==1,"infinite still walking network");
        for(int i=0;i<10000;i++)check(t.getFunnelPowerDemand(i)==0,"repeated RF");
        check(g.calls==1,"repeated walk");
        g.infinite=false;
        check(t.getFunnelPowerDemand(14)==42.5 && g.calls==2,"removed cell");
        g.infinite=true; t.proxy.offline=true;
        check(t.getFunnelPowerDemand(23)==23.375,"original GridAccessException fallback");
        t.proxy.offline=false; t.proxy.grid=new Grid();
        check(t.getFunnelPowerDemand(2)==42.5,"changed grid");
        System.out.println("PASS ordinary, infinite x10001, loss of infinite flag, inaccessible and changed grid passed");
    }
}
