package com.glodblock.github.client.gui.container;
import com.glodblock.github.client.gui.container.base.FCContainerMonitor;
import com.glodblock.github.network.SPacketMEUpdateBuffer;
import appeng.api.storage.data.*;
import net.minecraft.server.MinecraftServer;
import java.util.*;
import java.lang.reflect.*;

public class CheckV7 extends Check {
    static class FluidControl extends FCContainerMonitor {
        int count;
        protected void processItemList(){}
        protected void queueInventory(net.minecraft.inventory.ICrafting player){count++;}
    }
    static void pins(boolean merge) throws Exception {
        var hook=FCContainerMonitor.class.getDeclaredMethod("gtnh284$afterPins",boolean.class);
        hook.setAccessible(true);
        var field=FCContainerMonitor.class.getDeclaredField("pinsHandler");
        field.setAccessible(true);
        var wireless=new ContainerCraftingWireless();
        Viewer v=new Viewer(wireless);
        var handler=(appeng.items.contents.PinsHandler)field.get(wireless);
        var other=new FluidControl();
        other.field_75149_d.add(v.p);
        for(int i=0;i<=20;i++){
            hook.invoke(wireless,false);
            hook.invoke(other,false);
        }
        require(other.count==21);
        int reads=v.reads.size();
        System.out.println("21 stable pin checks, full reads="+reads+" non-item="+other.count);
        require(reads==(merge?3:21));
        handler.pins=new IAEItemStack[]{new Stack("ore",1)};
        hook.invoke(wireless,false);
        require(v.reads.size()==reads+1);
        hook.invoke(wireless,true);
        require(v.reads.size()==reads+2);
        handler.pins=new IAEItemStack[0];
        hook.invoke(wireless,false);
        require(v.reads.size()==reads+3);
        wireless.onListUpdate();
        require(v.reads.size()==reads+4);
        SPacketMEUpdateBuffer.flush();
        System.out.println("PASS changed, forced, removed pins and external resync");
    }
    static void edgeCases(){
        Viewer a=new Viewer(new ContainerCraftingWireless());
        Viewer b=new Viewer(new ContainerFluidPatternExWireless());
        MinecraftServer.tick=409;
        a.notify("large",9_000_000_000L);
        b.notify("old",0);
        for(int t=409;t<=415;t++){
            MinecraftServer.tick=t;
            a.c.update();b.c.update();
        }
        require(a.reads.isEmpty()&&b.reads.isEmpty());
        MinecraftServer.tick=416;
        a.c.update();b.c.update();
        a.notify("large",0);
        a.c.update();
        SPacketMEUpdateBuffer.flush();
        require(a.p.sent.get("large")==9_000_000_000L && b.p.sent.get("old")==0);
        MinecraftServer.tick=424;
        a.c.update();b.c.update();
        SPacketMEUpdateBuffer.flush();
        require(a.p.sent.get("large")==0 && a.reads.equals(List.of(416,424)) && b.reads.equals(List.of(416)));
        for(int t:new int[]{Integer.MAX_VALUE-7,Integer.MIN_VALUE,0}){
            MinecraftServer.tick=t;
            a.notify("wrap",a.reads.size()+1);
            a.c.update();
            SPacketMEUpdateBuffer.flush();
            require(a.reads.get(a.reads.size()-1)==t);
        }
        System.out.println("PASS wireless 64-bit counts, removal, last change, idle and tick wrap");
    }
    public static void main(String[] args) {
        try { run(args); } catch(Exception e) {throw new AssertionError(e);}
    }
    static void run(String[] args) throws Exception {
        boolean v7=args[0].equals("v7");
        boolean enabled=!Boolean.getBoolean("gtnh284.ae2fc.disableThrottle");
        for(var terminal:List.of(new ContainerCraftingWireless(),new ContainerItemMonitor(),
            new ContainerFluidPatternTerminal(),new ContainerFluidPatternTerminalEx(),
            new ContainerFluidPatternWireless(),new ContainerFluidPatternExWireless())){
            boolean gate=enabled && (v7 || terminal instanceof com.glodblock.github.client.gui.container.base.FCContainerEncodeTerminal);
            Viewer v=new Viewer(terminal);
            for(int t=1;t<=400;t++){
                MinecraftServer.tick=t;
                v.notify("dust",t);
                v.c.update();SPacketMEUpdateBuffer.flush();
                require(v.p.sent.getOrDefault("dust",0L)==(gate?t/8*8:t));
            }
            System.out.println(terminal.getClass().getSimpleName()+" reads="+v.reads.size());
            require(v.reads.size()==(gate?50:400));
            buffered(terminal,gate);
            if(gate)checkInteraction(terminal,v7?new ContainerCraftingWireless():new ContainerFluidPatternTerminalEx());
        }
        if(v7 && enabled)edgeCases();
        if(v7)pins(enabled&&!Boolean.getBoolean("gtnh284.ae2fc.disablePinCoalescing"));
    }
}
