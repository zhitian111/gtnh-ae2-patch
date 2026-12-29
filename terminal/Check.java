package com.glodblock.github.client.gui.container;

import java.util.*;
import com.glodblock.github.network.SPacketMEUpdateBuffer;
import appeng.api.networking.security.*;
import appeng.api.storage.data.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

public class Check {
    static class Stack implements IAEItemStack {
        long n;
        String k;
        Stack(String key,long count){k=key;n=count;}
        public IAEItemStack copy(){return new Stack(k,n);}
        public boolean equals(Object o){return o instanceof Stack x && k.equals(x.k);}
        public int hashCode(){return k.hashCode();}
        public String key(){return k;}
        public long count(){return n;}
        public IAEStack setStackSize(long val){n=val;return this;}
    }
    static class Items implements IItemList {
        Map<String,IAEItemStack> data=new HashMap<>();
        public void add(IAEStack s){var i=(Stack)s;data.put(i.k,new Stack(i.k,i.n));}
        public boolean isEmpty(){return data.isEmpty();}
        public void resetStatus(){data.clear();}
        public Iterator<IAEItemStack> iterator(){return data.values().iterator();}
        public IAEStack findPrecise(IAEStack s){return data.get(((Stack)s).k);}
    }
    static void require(boolean ok){if(!ok)throw new AssertionError("tick "+MinecraftServer.tick);}
    static class Viewer {
        Items store=new Items();
        List<Integer> reads=new ArrayList<>();
        EntityPlayerMP p=new EntityPlayerMP();
        ContainerItemMonitor c;
        Viewer(ContainerItemMonitor terminal){
            c=terminal; p.field_71070_bA=c;
            c.items=new Items();
            c.monitor=()->{reads.add(MinecraftServer.tick);return store;};
            c.field_75149_d.add(p);
            store.add(new Stack("old",2));
            c.queueInventory(p); SPacketMEUpdateBuffer.flush();
            require(p.sent.get("old")==2 && reads.size()==1);
            reads.clear();
        }
        void change(String key,long n,BaseActionSource source) {
            long before=store.data.containsKey(key)?store.data.get(key).count():0;
            if(n==before)return;
            if(n==0)store.data.remove(key);else store.add(new Stack(key,n));
            c.postChange(null,List.of(new Stack(key,n-before)),source);
        }
        void notify(String key,long n){change(key,n,null);}
    }

    static void checkInteraction(ContainerItemMonitor owner,ContainerItemMonitor second){
        MinecraftServer.tick=801;
        Viewer a=new Viewer(owner), b=new Viewer(second);
        var actor=new PlayerSource(a.p);
        var machine=new BaseActionSource();
        a.change("product",7,machine);
        a.c.update(); SPacketMEUpdateBuffer.flush();
        require(a.reads.isEmpty());
        // Both observers see the same network event. Only the actor is urgent.
        a.change("old",0,actor);
        b.change("old",0,actor);
        a.change("deposit",96,actor);
        a.change("deposit",128,actor);
        require(a.reads.isEmpty()); // never read the grid inside a listener
        a.c.update(); SPacketMEUpdateBuffer.flush(); b.c.update(); SPacketMEUpdateBuffer.flush();
        require(a.reads.equals(List.of(801)) && a.p.sent.get("old")==0 && a.p.sent.get("deposit")==128);
        require(b.reads.isEmpty() && b.p.sent.get("old")==2);
        // Another click after the first flush, then a machine changes the same key.
        a.change("deposit",64,actor);
        a.c.update(); SPacketMEUpdateBuffer.flush();
        require(a.reads.size()==1);
        MinecraftServer.tick=802;
        a.change("deposit",60,machine);
        a.c.update(); SPacketMEUpdateBuffer.flush();
        require(a.p.sent.get("deposit")==60 && a.reads.equals(List.of(801,802)));
        MinecraftServer.tick=803;
        a.change("deposit",0,actor);
        a.c.update(); SPacketMEUpdateBuffer.flush();
        require(a.p.sent.get("deposit")==0);
        for(int t=804;t<=808;t++){
            MinecraftServer.tick=t;
            a.change("product",t,machine);
            a.c.update(); SPacketMEUpdateBuffer.flush();b.c.update(); SPacketMEUpdateBuffer.flush();
        }
        require(a.reads.equals(List.of(801,802,803,808)));
        require(b.reads.equals(List.of(808)) && b.p.sent.get("old")==0);
        require(a.p.sent.get("product")==808);
        System.out.println("PASS owner deposits, withdrawals, batching, same-tick tail, other player and machines");
    }
    static void buffered(ContainerItemMonitor terminal, boolean newest){
        Viewer v=new Viewer(terminal);
        var src=new PlayerSource(v.p);
        MinecraftServer.tick=901;
        v.change("old",10,src);
        v.change("other",42,src);
        v.c.update();
        MinecraftServer.tick=902;
        v.change("old",0,src);
        v.c.update();
        SPacketMEUpdateBuffer.flush();
        System.out.println(terminal.getClass().getSimpleName()+" buffered count="+v.p.sent.get("old")+" expected="+(newest?0:10));
        require(v.p.sent.get("old")== (newest?0:10) && v.p.sent.get("other")==42);
    }
    public static void main(String[] args){
        MinecraftServer.tick=1;
        Viewer a=new Viewer(new ContainerFluidPatternTerminal());
        Viewer b=new Viewer(new ContainerFluidPatternTerminalEx());
        Viewer other=new Viewer(new ContainerItemMonitor());
        for(int t=1;t<=400;t++){
            MinecraftServer.tick=t;
            for(Viewer v:List.of(a,b,other)){
                v.notify("ore",t);
                v.c.update(); SPacketMEUpdateBuffer.flush();
            }
        }
        System.out.println("400 dirty ticks, reads normal="+a.reads.size()+" extended="+b.reads.size()+" control="+other.reads.size());
        int interval=Integer.parseInt(args[0]);
        buffered(new ContainerFluidPatternTerminal(),interval==8);
        buffered(new ContainerFluidPatternTerminalEx(),interval==8);
        buffered(new ContainerItemMonitor(),false);
        if(interval==8) checkInteraction(new ContainerFluidPatternTerminal(),new ContainerFluidPatternTerminalEx());
        require(a.reads.equals(b.reads) && a.reads.size()==400/interval && other.reads.size()==400);
        for(int t=401;t<=408;t++){
            MinecraftServer.tick=t;
            if(t==401){a.notify("old",0);b.notify("ore",9000000000L);}
            if(t==402)a.notify("rare",8);
            a.c.update(); SPacketMEUpdateBuffer.flush();b.c.update(); SPacketMEUpdateBuffer.flush();
            if(t==408){
                require(a.p.sent.get("old")==0 && a.p.sent.get("rare")==8);
                require(b.p.sent.get("old")==2 && b.p.sent.get("ore")==9000000000L);
            }
        }
        require(a.reads.size()==400/interval+(interval==1?2:1));
        require(b.reads.size()==400/interval+1);
        if(interval==8){
            checkInteraction(new ContainerFluidPatternTerminalEx(),new ContainerFluidPatternTerminal());
            MinecraftServer.tick=408;
            Viewer late=null;
            for(int t=409;t<=424;t++){
                MinecraftServer.tick=t;
                if(t==411)late=new Viewer(new ContainerFluidPatternTerminalEx());
                a.notify("ore",t);
                a.c.update(); SPacketMEUpdateBuffer.flush();
                a.notify("ore",t+1);
                a.c.update(); SPacketMEUpdateBuffer.flush();
                if(late!=null){late.notify("ore",t);late.c.update(); SPacketMEUpdateBuffer.flush();}
            }
            var aligned=List.of(416,424);
            require(late.reads.equals(aligned) && a.reads.subList(a.reads.size()-2,a.reads.size()).equals(aligned));
            MinecraftServer.tick=432;
            a.c.update(); SPacketMEUpdateBuffer.flush();
            require(a.p.sent.get("ore")==425);
            for(int t:new int[]{Integer.MAX_VALUE-7,Integer.MIN_VALUE,0}){
                MinecraftServer.tick=t;
                a.notify("wrap",a.reads.size()+1);
                a.c.update(); SPacketMEUpdateBuffer.flush();
                require(a.reads.get(a.reads.size()-1)==t);
            }
            System.out.println("PASS staggered opens, same-tick calls, deferred last change and tick wrap");
        }
        System.out.println("PASS initial sync, idle, removal, distinct keys, large counts, isolation");
    }
}
