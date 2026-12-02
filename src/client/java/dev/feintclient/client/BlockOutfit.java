package dev.feintclient.client;

import dev.feintclient.aura.client.cosmetic.Anchor;
import dev.feintclient.aura.client.cosmetic.aura.AuraContext;
import dev.feintclient.aura.client.render.Meshes;
import dev.feintclient.aura.cosmetic.Finishes;
import org.joml.Quaternionf;

public final class BlockOutfit {
    private static final Quaternionf IDENTITY = new Quaternionf();
    public static boolean headless() {
        return ClientSettings.enabled("korblox") && !VisualOptions.get("korblox").equals("Spike only");
    }
    public static boolean spike(int leg) {
        if (!ClientSettings.enabled("korblox")) return false;
        return switch (VisualOptions.get("korblox")) {
            case "Left" -> leg == Anchor.LEFT_LEG;
            case "Both" -> true;
            case "Headless only" -> false;
            default -> leg == Anchor.RIGHT_LEG;
        };
    }
    static void draw(AuraContext c) {
        var m=c.mesh;
        try {
            for(int leg : new int[]{Anchor.RIGHT_LEG,Anchor.LEFT_LEG}) if(spike(leg)) {
                m.transform(c.anchor.limb(leg)); drawSpike(m);
            }
        } finally { m.transform(null); }
    }
    private static final double[][] SPIKE = spikeVertices();
    private static double[][] spikeVertices() {
        var s=SpikeMesh.v(); var out=new double[s.vertices()][6];
        for(int i=0;i<out.length;i++) for(int k=0;k<3;k++) {
            double sign=k==1?-1:1;
            out[i][k]=sign*s.positions()[i*3+k]/16;
            out[i][k+3]=sign*s.normals()[i*3+k];
        }
        return out;
    }
    private static void drawSpike(Meshes m) {
        var shape=SpikeMesh.v(); var faces=shape.quads();
        m.finish(Finishes.KERATIN);
        for(int i=0;i<faces.length;i+=4) {
            int a=faces[i],b=faces[i+1],c=faces[i+2],d=faces[i+3];
            int tint=dev.feintclient.aura.client.render.Fx.lerp(0xff1c2121,0xff64a3ae,shape.gradient()[a]);
            m.quad(SPIKE[a],SPIKE[b],SPIKE[c],SPIKE[d],tint,tint,tint,tint);
        }
    }
}
