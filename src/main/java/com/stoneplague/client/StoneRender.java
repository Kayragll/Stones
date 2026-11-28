package com.stoneplague.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Taşlaşmış bir canlı çizilirken her küp yüzeyinin UV'sini yeniden hesaplar:
 * modelin kendi texture haritası yerine her yüz (kafanın önü, kolun yanı...) taş deseninin
 * kendi boyutundaki ayrı bir parçasını alır. Yüz başına parça, canlıya göre değişir.
 */
public final class StoneRender {
    private StoneRender() {}

    /** Render thread'de: şu an taşlaşmış bir model mi çiziliyor? */
    public static boolean active;
    /** Çizilen canlıya özel tohum (her canlı farklı desen parçaları alır). */
    public static int seed;
    /** Canlıya özel genel ton (Karartan daha koyu). */
    public static float tone = 1.0F;

    private static int mix(int h) {
        h ^= h >>> 16;
        h *= 0x7feb352d;
        h ^= h >>> 15;
        h *= 0x846ca68b;
        h ^= h >>> 16;
        return h;
    }

    public static void compileCube(Object cube, ModelPart.Polygon[] polygons, PoseStack.Pose pose,
                                   VertexConsumer buffer, int light, int overlay, int color) {
        int tile = StoneTexture.TILE_SIZE;
        float atlas = tile * 4.0F;
        boolean shading;
        try {
            shading = ClientConfig.PART_SHADING.get();
        } catch (IllegalStateException e) {
            shading = true;
        }

        int cubeHash = mix(System.identityHashCode(cube) ^ seed);
        // Parça başına ton: her parça hafif farklı renkte taş gibi.
        float partTone = (shading ? 0.86F + (cubeHash >>> 24) / 255.0F * 0.14F : 1.0F) * tone;
        int ca = color >>> 24, cr = (color >> 16) & 0xFF, cg = (color >> 8) & 0xFF, cb = color & 0xFF;

        Matrix4f matrix = pose.pose();
        Vector3f tmp = new Vector3f();
        float[] lu = new float[4], lv = new float[4];

        for (int p = 0; p < polygons.length; p++) {
            ModelPart.Polygon polygon = polygons[p];
            ModelPart.Vertex[] verts = polygon.vertices;

            // Yüzün sabit ekseni (normal yönü) ve üzerinde uzandığı iki eksen.
            float nx = Math.abs(polygon.normal.x()), ny = Math.abs(polygon.normal.y());
            int axisA, axisB;
            boolean side;
            if (ny > 0.5F) {        // üst / alt yüz
                axisA = 0; axisB = 2; side = false;
            } else if (nx > 0.5F) { // doğu / batı yüzü
                axisA = 2; axisB = 1; side = true;
            } else {                // kuzey / güney yüzü
                axisA = 0; axisB = 1; side = true;
            }

            float minA = Float.MAX_VALUE, maxA = -Float.MAX_VALUE, minB = Float.MAX_VALUE, maxB = -Float.MAX_VALUE;
            for (ModelPart.Vertex v : verts) {
                float a = v.pos.get(axisA), b = v.pos.get(axisB);
                minA = Math.min(minA, a); maxA = Math.max(maxA, a);
                minB = Math.min(minB, b); maxB = Math.max(maxB, b);
            }
            float w = maxA - minA, h = maxB - minB;

            // Bu yüz için desende bir parça seç.
            int fh = mix(cubeHash + p * 0x9E3779B9);
            int fh2 = mix(fh);
            float ou, ov, scale = 1.0F;
            int iw = (int) Math.ceil(w), ih = (int) Math.ceil(h);
            if (iw <= tile && ih <= tile) {
                // Tek bir karo içinde kal: dikiş izi asla görünmez.
                ou = ((fh & 3) * tile) + Math.floorMod(fh >>> 2, tile - iw + 1);
                ov = (((fh >>> 12) & 3) * tile) + Math.floorMod(fh2, tile - ih + 1);
            } else {
                float big = Math.max(w, h);
                if (big > atlas) scale = atlas / big;
                ou = Math.floorMod(fh, Math.max(1, (int) (atlas - w * scale) + 1));
                ov = Math.floorMod(fh2, Math.max(1, (int) (atlas - h * scale) + 1));
            }

            for (int i = 0; i < verts.length; i++) {
                ModelPart.Vertex v = verts[i];
                lu[i] = (v.pos.get(axisA) - minA) * scale;
                lv[i] = (v.pos.get(axisB) - minB) * scale;
            }

            Vector3f n = pose.transformNormal(polygon.normal, tmp);
            float nX = n.x(), nY = n.y(), nZ = n.z();
            for (int i = 0; i < verts.length; i++) {
                ModelPart.Vertex v = verts[i];
                float shade = partTone;
                if (shading && side && h > 0) {
                    // Yukarıdan aşağı hafif koyulaşma (model Y ekseni aşağı doğru artar).
                    shade *= 1.0F - 0.12F * (lv[i] / (h * scale));
                }
                int c = (ca << 24) | ((int) (cr * shade) << 16) | ((int) (cg * shade) << 8) | (int) (cb * shade);
                Vector3f pos = matrix.transformPosition(v.pos.x() / 16.0F, v.pos.y() / 16.0F, v.pos.z() / 16.0F, tmp);
                buffer.addVertex(pos.x(), pos.y(), pos.z(), c,
                        (ou + lu[i]) / atlas, (ov + lv[i]) / atlas, overlay, light, nX, nY, nZ);
            }
        }
    }
}
