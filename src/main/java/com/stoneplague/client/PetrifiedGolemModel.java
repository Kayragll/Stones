package com.stoneplague.client;

import com.stoneplague.entity.PetrifiedGolem;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Demir golem modelinin parçaları, taşlaşmış golem için (vanilla model sadece IronGolem ile çalışır). */
public class PetrifiedGolemModel extends HierarchicalModel<PetrifiedGolem> {
    private final ModelPart root, head, rightArm, leftArm, rightLeg, leftLeg;

    public PetrifiedGolemModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(PetrifiedGolem entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        float swing = Mth.triangleWave(limbSwing, 13.0F) * limbSwingAmount;
        rightLeg.xRot = -1.5F * swing;
        leftLeg.xRot = 1.5F * swing;
        rightLeg.yRot = 0.0F;
        leftLeg.yRot = 0.0F;
        // Golem yürüyüşü gibi kollar bacaklarla ters sallanır.
        rightArm.xRot = (-0.2F + 1.5F * Mth.triangleWave(limbSwing, 13.0F)) * limbSwingAmount;
        leftArm.xRot = (-0.2F - 1.5F * Mth.triangleWave(limbSwing, 13.0F)) * limbSwingAmount;
    }
}
