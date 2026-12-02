package dev.feintclient.client;

import java.nio.file.*;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

public final class Appearance {
    private Appearance() {}
    public static void parts(PlayerModel m,boolean own) {
        m.head.skipDraw=m.hat.skipDraw=own && BlockOutfit.headless();
        m.body.skipDraw=m.jacket.skipDraw=m.leftArm.skipDraw=m.rightArm.skipDraw=m.leftSleeve.skipDraw=m.rightSleeve.skipDraw=false;
        m.rightLeg.skipDraw=m.rightPants.skipDraw=own && BlockOutfit.spike(2);
        m.leftLeg.skipDraw=m.leftPants.skipDraw=own && BlockOutfit.spike(3);
    }
    private static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("feintclient","selected_skin");
    private static String cachedFile="";
    private static long checked, modified;
    private static PlayerSkin cachedSkin;
    static void init() {
        try { Files.createDirectories(folder()); } catch(java.io.IOException ignored) {}
    }
    private static Path folder() { return Minecraft.getInstance().gameDirectory.toPath().resolve("config/feint-skins"); }
    public static String alias() {
        if(ClientSettings.enabled("name_changer")) return VisualOptions.get("name_changer");
        if(ClientSettings.enabled("appearance")) {
            var mc=Minecraft.getInstance();
            var info=mc.getConnection()==null?null:mc.getConnection().getPlayerInfoIgnoreCase(VisualOptions.get("appearance"));
            if(info!=null) return info.getProfile().name();
        }
        return "";
    }
    public static PlayerSkin resolve(PlayerSkin fallback) {
        var mc=Minecraft.getInstance();
        boolean copy=ClientSettings.enabled("appearance");
        if(!copy && !ClientSettings.enabled("skin_changer")) return fallback;
        String value=VisualOptions.get(copy?"appearance":"skin_changer");
        if(value.isBlank()) return fallback;
        var info=mc.getConnection()==null?null:mc.getConnection().getPlayerInfoIgnoreCase(value);
        if(info!=null) {
            var skin=info.getSkin();
            return copy?skin:new PlayerSkin(skin.body(),fallback.cape(),fallback.elytra(),skin.model(),skin.secure());
        }
        if(copy || !value.matches("[\\p{L}\\p{N} _.-]{1,76}\\.[pP][nN][gG]")) return fallback;
        long now=System.nanoTime();
        if(!value.equals(cachedFile) || now-checked>2_000_000_000L) {
            boolean changed=!value.equals(cachedFile);
            cachedFile=value; checked=now;
            try {
                Path file=folder().resolve(value);
                long stamp=Files.getLastModifiedTime(file).toMillis();
                if(changed || modified!=stamp || cachedSkin==null) {
                    modified=stamp; cachedSkin=null;
                    if(Files.size(file)>131072) return fallback;
                    try(var in=Files.newInputStream(file)) {
                        var image=NativeImage.read(in);
                        if(image.getWidth()!=64 || image.getHeight()!=64) { image.close(); return fallback; }
                        boolean slim=(image.getPixel(54,20)>>>24)==0 && (image.getPixel(46,52)>>>24)==0;
                        mc.getTextureManager().register(TEXTURE,new DynamicTexture(()->"Feint skin",image));
                        cachedSkin=new PlayerSkin(new ClientAsset.ResourceTexture(TEXTURE,TEXTURE),null,null,
                            slim?PlayerModelType.SLIM:PlayerModelType.WIDE,false);
                    }
                }
            } catch(Exception ignored) { cachedSkin=null; }
        }
        return cachedSkin==null?fallback:new PlayerSkin(cachedSkin.body(),fallback.cape(),fallback.elytra(),cachedSkin.model(),false);
    }
}
