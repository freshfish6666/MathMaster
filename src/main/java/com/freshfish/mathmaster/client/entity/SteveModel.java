package com.freshfish.mathmaster.client.entity;

import com.freshfish.mathmaster.entity.SteveApplePiston;
import com.freshfish.mathmaster.entity.SteveDispenserVolley;
import com.freshfish.mathmaster.entity.SteveEntity;
import com.freshfish.mathmaster.entity.SteveFootwork;
import com.freshfish.mathmaster.entity.StevePhaseTransition;
import com.freshfish.mathmaster.entity.SteveStickyPiston;
import com.freshfish.mathmaster.entity.SteveSwordAttack;
import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class SteveModel extends PlayerModel<SteveEntity> {
    private static final float DRAW_TICK = 3.0F;
    private static final float HIP_Y = 12.0F;

    private static final SwordPose DRAW = new SwordPose(.24F, .60F, -.12F, 1.45F, -.35F,
            new Arm(-.30F, -.30F, .58F, -1.43F), new Arm(-.54F, .30F, -.10F, -.90F),
            -.33F, -.62F, 2.6F, -3.8F);
    private static final SwordPose CONTACT = new SwordPose(.27F, -.27F, .07F, 1.25F, -.82F,
            new Arm(-1.49F, -.13F, .20F, -.25F), new Arm(-.40F, .19F, -.22F, -.80F),
            1.10F, .14F, 2.2F, -3.8F);
    private static final SwordPose FOLLOW = new SwordPose(.23F, -.61F, .17F, 1.40F, -.64F,
            new Arm(-1.02F, -.80F, -.06F, -.54F), new Arm(.10F, .14F, -.32F, -.50F),
            1.65F, .32F, 2.0F, -3.8F);

    private static final SwordPose RETURN_DRAW = new SwordPose(.13F, -.65F, .08F, 1.22F, -.38F,
            new Arm(-.63F, -.80F, .02F, -1.08F), new Arm(-.48F, .16F, -.25F, -.69F),
            1.18F, .31F, 1.7F, -3.05F);
    private static final SwordPose RETURN_CONTACT = new SwordPose(.22F, .03F, -.04F, 1.15F, -.56F,
            new Arm(-1.37F, -.02F, .24F, -.36F), new Arm(-.17F, .24F, -.39F, -.64F),
            .97F, -.18F, .85F, -3.9F);
    private static final SwordPose RETURN_FOLLOW = new SwordPose(.16F, .45F, -.14F, .8F, -.32F,
            new Arm(-1.45F, .21F, .47F, -.70F), new Arm(.06F, .25F, -.39F, -.63F),
            .58F, -.46F, 1.0F, -3.55F);
    private static final SwordPose STEP_DRAW = new SwordPose(.22F, .47F, -.02F, 1.50F, -.13F,
            new Arm(-.03F, -.19F, .47F, -1.16F), new Arm(-.53F, .19F, -.28F, -.57F),
            .61F, -.13F, 1.42F, -2.23F);
    private static final SwordPose STEP_CONTACT = new SwordPose(.28F, -.19F, .03F, 1.39F, -.69F,
            new Arm(-1.27F, -.29F, .11F, -.29F), new Arm(-.21F, .26F, -.31F, -.68F),
            1.20F, .28F, 2.13F, -3.63F);
    private static final SwordPose STEP_FOLLOW = new SwordPose(.21F, -.60F, .10F, 1.2F, -.56F,
            new Arm(-.84F, -.79F, -.08F, -.67F), new Arm(.14F, .12F, -.38F, -.52F),
            1.70F, .44F, 2.32F, -3.01F);

    private static final SwordPose PROBE = new SwordPose(.18F, .30F, -.04F, 1.42F, -.38F,
            new Arm(-.28F, -.20F, .23F, -.90F), new Arm(-.49F, .19F, -.20F, -.83F),
            .95F, .21F, 2.45F, -3.64F);
    private static final SwordPose FEINT = new SwordPose(.24F, .51F, -.10F, 1.65F, -.56F,
            new Arm(-.20F, -.29F, .45F, -1.30F), new Arm(-.60F, .27F, -.18F, -.73F),
            .02F, -.32F, 2.88F, -4.12F);
    private static final SwordPose RUSH = new SwordPose(.42F, .26F, -.05F, 1.48F, -.54F,
            new Arm(.46F, -.19F, .26F, -1.26F), new Arm(-.65F, .09F, -.18F, -.82F),
            .64F, .41F, 2.7F, -3.9F);

    // Pull with the left shoulder and load the right arm before crossing into the existing sword cut.
    private static final Arm PISTON_TUCK = new Arm(.12F, .18F, -.49F, -.68F);
    private static final SwordPose PISTON_READY = new SwordPose(-.06F, .14F, -.12F, 1.30F, .24F,
            new Arm(.22F, -.27F, .38F, -.96F), PISTON_TUCK, .92F, .39F, 2.62F, -3.16F);
    private static final SwordPose PISTON_THRUST = new SwordPose(.22F, .36F, -.03F, 1.80F, -.69F,
            new Arm(.38F, -.15F, .44F, -.88F), PISTON_TUCK, .77F, .26F, 3.32F, -3.92F);
    private static final SwordPose PISTON_PULL = new SwordPose(-.17F, .31F, -.08F, 1.85F, .38F,
            new Arm(.02F, -.25F, .52F, -1.06F), PISTON_TUCK, .29F, -.22F, 2.52F, -3.04F);

    private static final SwordPose SWORD_GUARD = new SwordPose(.08F, -.12F, -.04F, 1.8F, -.12F,
            new Arm(-.96F, -.43F, .04F, -1.03F), new Arm(-.77F, .25F, -.14F, -.95F),
            1.23F, -1.17F, 2.25F, -2.9F);
    private static final SwordPose GUARD_IMPACT = new SwordPose(-.16F, -.26F, .10F, 2.25F, .35F,
            new Arm(-.76F, -.37F, .12F, -1.27F), new Arm(-.64F, .32F, -.18F, -1.10F),
            1.18F, -1.11F, 2.85F, -2.8F);
    private static final SwordPose SPIN_CUT = new SwordPose(.10F, .08F, -.18F, 1.65F, -.16F,
            new Arm(-.54F, .20F, 1.10F, -.19F), new Arm(.16F, .23F, -.61F, -.57F),
            .93F, .73F, 3.1F, -3.2F);
    private static final SwordPose SPIN_TURN = new SwordPose(.04F, -.16F, .12F, 2.7F, .08F,
            new Arm(-.62F, .29F, 1.08F, -.19F), new Arm(-.06F, .20F, -.51F, -.58F),
            .86F, .70F, 2.5F, -3.65F);
    private static final SwordPose SPIN_LAND = new SwordPose(.29F, -.21F, .09F, 3.0F, -.48F,
            new Arm(-.93F, .12F, .64F, -.38F), new Arm(-.25F, .24F, -.48F, -.69F),
            1.20F, .49F, 3.05F, -3.65F);

    private static final SwordPose SLAM_RAISE = new SwordPose(-.10F, .02F, 0, 1.0F, .10F,
            new Arm(-2.36F, -.20F, .35F, -.64F), new Arm(-2.38F, .25F, -.35F, -.71F),
            .36F, -.07F, 1.3F, -1.7F);
    private static final SwordPose SLAM_IMPACT = new SwordPose(.63F, -.04F, -.03F, 3.1F, -.72F,
            new Arm(-.78F, -.08F, -.38F, -.10F), new Arm(-.81F, .19F, .40F, -.20F),
            .66F, -.14F, 2.4F, -2.6F);
    private static final SwordPose SLAM_LAND = new SwordPose(.41F, -.08F, .03F, 2.8F, -.70F,
            new Arm(-.67F, -.12F, -.38F, -.39F), new Arm(-.69F, .20F, .39F, -.45F),
            .48F, -.16F, 2.2F, -2.5F);

    private static final SwordPose AXE_RAISE = new SwordPose(-.16F, .23F, -.08F, .90F, .09F,
            new Arm(-2.47F, -.18F, .40F, -.54F), new Arm(-.61F, .24F, -.31F, -.86F),
            .36F, .12F, 1.55F, -2.25F);
    private static final SwordPose AXE_CONTACT = new SwordPose(.35F, -.14F, .08F, 1.65F, -.34F,
            new Arm(-1.38F, -.08F, .18F, -.15F), new Arm(-.25F, .27F, -.46F, -.64F),
            .76F, .10F, 2.10F, -3.10F);
    private static final SwordPose AXE_FOLLOW = new SwordPose(.32F, -.25F, .12F, 1.85F, -.32F,
            new Arm(-.63F, -.29F, .10F, -.31F), new Arm(.03F, .21F, -.46F, -.66F),
            .95F, .24F, 1.95F, -2.80F);

    private static final SwordPose PEARL_DRAW = new SwordPose(-.07F, .30F, -.08F, .95F, .10F,
            new Arm(-2.0F, -.35F, .41F, -.76F), new Arm(-.36F, .24F, -.23F, -.68F),
            .28F, .03F, 1.55F, -2.6F);
    private static final SwordPose PEARL_RELEASE = new SwordPose(.23F, -.12F, .05F, 1.10F, -.22F,
            new Arm(-1.62F, -.04F, .22F, -.15F), new Arm(.05F, .17F, -.35F, -.68F),
            .44F, .14F, 1.60F, -2.75F);
    private static final SwordPose ROD_DRAW = new SwordPose(-.12F, .31F, -.10F, .98F, .22F,
            new Arm(-1.77F, -.16F, .28F, -1.12F), new Arm(-.38F, .22F, -.25F, -.52F),
            -.30F, -.12F, 1.55F, -2.70F);
    private static final SwordPose ROD_EXTEND = new SwordPose(.15F, -.11F, .03F, 1.15F, -.26F,
            new Arm(-1.53F, -.06F, .17F, -.20F), new Arm(-.41F, .22F, -.28F, -.73F),
            .83F, .24F, 1.60F, -2.75F);
    private static final SwordPose ROD_RETRACT = new SwordPose(-.22F, .15F, .05F, 1.60F, .20F,
            new Arm(-.98F, -.12F, .22F, -.90F), new Arm(-.75F, .26F, -.16F, -1.01F),
            .53F, .02F, 2.05F, -3.12F);
    private static final SwordPose LIFT_DRAW = new SwordPose(.30F, .32F, -.12F, 2.35F, .20F,
            new Arm(.18F, -.32F, .51F, -.64F), new Arm(-.45F, .16F, -.23F, -.80F),
            .05F, -.53F, 2.35F, -3.25F);
    private static final SwordPose LIFT_CONTACT = new SwordPose(-.05F, -.20F, .09F, 1.04F, -.42F,
            new Arm(-2.02F, -.16F, .18F, -.17F), new Arm(-.14F, .20F, -.39F, -.87F),
            .30F, .21F, 1.55F, -3.30F);
    private static final SwordPose LIFT_FOLLOW = new SwordPose(-.10F, -.28F, .11F, 1.06F, -.35F,
            new Arm(-2.14F, -.30F, .28F, -.50F), new Arm(-.18F, .15F, -.35F, -.73F),
            .36F, .36F, 1.80F, -3.24F);

    private static final SwordPose SWEEP_FOLLOW = new SwordPose(.23F, .48F, -.11F, 1.05F, -.28F,
            new Arm(-1.14F, .24F, .47F, -.53F), new Arm(.10F, .25F, -.37F, -.58F),
            .59F, -.43F, 1.18F, -3.4F);

    private static final SwordPose ROLL_TUCK = new SwordPose(.29F, .08F, -.08F, 4.3F, .08F,
            new Arm(-.86F, -.16F, .43F, -1.33F), new Arm(-.97F, .20F, -.27F, -1.36F),
            .05F, -.71F, 1.88F, -2.10F);
    private static final SwordPose ROLL_KNEEL = new SwordPose(.28F, .25F, -.11F, 3.7F, .1F,
            new Arm(-.33F, -.25F, .52F, -.81F), new Arm(-.44F, .26F, -.34F, -.94F),
            -.24F, -.50F, 2.77F, -3.15F);
    private static final SwordPose ROLL_DRAW = new SwordPose(.21F, .47F, -.13F, 2.62F, -.1F,
            new Arm(.15F, -.31F, .49F, -.59F), new Arm(-.37F, .21F, -.27F, -.80F),
            -.17F, -.57F, 2.33F, -3.05F);
    private static final SwordPose ROLL_CONTACT = new SwordPose(-.09F, -.46F, .15F, 1.19F, -.55F,
            new Arm(-1.88F, -.52F, -.10F, -.14F), new Arm(-.17F, .21F, -.47F, -.67F),
            .17F, .38F, 1.68F, -3.41F);
    private static final SwordPose ROLL_FOLLOW = new SwordPose(-.11F, -.60F, .16F, .98F, -.34F,
            new Arm(-2.37F, -.64F, -.18F, -.44F), new Arm(.16F, .15F, -.51F, -.77F),
            .41F, .45F, 1.60F, -3.02F);

    private static final Arm MACE_DIVE_WEAPON = new Arm(-.65F, -.16F, .46F, -1.03F);
    private static final Arm MACE_DIVE_FREE = new Arm(.31F, .17F, -.46F, -.53F);
    private static final SwordPose MACE_IMPACT = new SwordPose(.57F, -.12F, .10F, 1.90F, -.61F,
            new Arm(-.98F, -.13F, .24F, -.12F), new Arm(-.60F, .23F, -.30F, -.47F),
            .34F, .11F, 1.7F, -2.85F);
    private static final SwordPose MACE_FOLLOW = new SwordPose(.16F, -.04F, -.05F, 1.48F, -.13F,
            new Arm(-.59F, -.27F, .38F, -.68F), new Arm(-.14F, .18F, -.42F, -.61F),
            .56F, .20F, 2.3F, -2.95F);

    private static final List<Keyframe> SINGLE = List.of(
            new Keyframe(DRAW_TICK, DRAW),
            new Keyframe(SteveSwordAttack.SINGLE.contactTick(), CONTACT),
            new Keyframe(SteveSwordAttack.SINGLE.followThroughTick(), FOLLOW));
    private static final List<Keyframe> DOUBLE = List.of(
            SINGLE.get(0), SINGLE.get(1), SINGLE.get(2),
            new Keyframe(SteveSwordAttack.RETURN_DRAW_TICK, RETURN_DRAW),
            new Keyframe(SteveSwordAttack.RETURN_CONTACT_TICK, RETURN_CONTACT),
            new Keyframe(SteveSwordAttack.DOUBLE.followThroughTick(), RETURN_FOLLOW));
    private static final List<Keyframe> SIDE_STEP = List.of(
            new Keyframe(4.5F, STEP_DRAW),
            new Keyframe(SteveSwordAttack.SIDE_STEP.contactTick(), STEP_CONTACT),
            new Keyframe(SteveSwordAttack.SIDE_STEP.followThroughTick(), STEP_FOLLOW));

    private static final List<Keyframe> STICKY_PULL = List.of(
            new Keyframe(SteveStickyPiston.EXTEND - 1, PISTON_READY),
            new Keyframe(SteveStickyPiston.RETRACT - 1, PISTON_THRUST),
            new Keyframe(SteveStickyPiston.RELEASE, PISTON_PULL),
            new Keyframe(SteveStickyPiston.SWORD_CONTACT - 2, DRAW),
            new Keyframe(SteveStickyPiston.SWORD_CONTACT, CONTACT),
            new Keyframe(SteveStickyPiston.SWORD_CONTACT + 2, FOLLOW));
    private static final List<Keyframe> STICKY_PUSH = List.of(
            new Keyframe(SteveStickyPiston.PUSH - 1, PISTON_READY),
            new Keyframe(SteveStickyPiston.RECOVER - 1, PISTON_THRUST),
            new Keyframe(SteveStickyPiston.RECOVER, PISTON_THRUST),
            new Keyframe(SteveStickyPiston.RECOVER + 3, PISTON_PULL));

    private static final List<Keyframe> GUARD = List.of(
            new Keyframe(SteveSwordAttack.GUARD_RAISED_TICK, SWORD_GUARD),
            new Keyframe(SteveSwordAttack.GUARD.followThroughTick(), SWORD_GUARD));
    private static final List<Keyframe> SPIN = List.of(
            new Keyframe(2, GUARD_IMPACT),
            new Keyframe(SteveSwordAttack.SPIN.contactTick(), SPIN_CUT),
            new Keyframe((SteveSwordAttack.SPIN_START_TICK + SteveSwordAttack.SPIN_END_TICK) / 2.0F, SPIN_TURN),
            new Keyframe(SteveSwordAttack.SPIN_WIND_END_TICK - 1, SPIN_CUT),
            new Keyframe(SteveSwordAttack.SPIN_END_TICK, SPIN_LAND));

    private static final List<Keyframe> SLAM = List.of(
            new Keyframe(4, SLAM_RAISE),
            new Keyframe(SteveSwordAttack.SLAM_HOLD_TICKS + 2, SLAM_RAISE),
            new Keyframe(SteveSwordAttack.SLAM.contactTick(), SLAM_IMPACT),
            new Keyframe(SteveSwordAttack.SLAM.followThroughTick(), SLAM_LAND));

    private static final List<Keyframe> AXE_CHOP = List.of(
            new Keyframe(4, AXE_RAISE),
            new Keyframe(6, AXE_RAISE),
            new Keyframe(SteveSwordAttack.AXE_CHOP.contactTick(), AXE_CONTACT),
            new Keyframe(11, AXE_FOLLOW));

    private static final List<Keyframe> PEARL_THROW = List.of(
            new Keyframe(3.5F, PEARL_DRAW),
            new Keyframe(SteveSwordAttack.PEARL_THROW.contactTick(), PEARL_RELEASE),
            new Keyframe(6, PEARL_RELEASE));
    private static final List<Keyframe> ROD_CAST = List.of(
            new Keyframe(3, ROD_DRAW),
            new Keyframe(SteveSwordAttack.ROD_CAST.contactTick(), ROD_EXTEND),
            new Keyframe(SteveSwordAttack.ROD_CAST.followThroughTick(), ROD_EXTEND));
    private static final List<Keyframe> ROD_REEL = List.of(
            new Keyframe(3, ROD_RETRACT),
            new Keyframe(SteveSwordAttack.ROD_REEL.followThroughTick(), ROD_RETRACT));
    private static final List<Keyframe> LIFT_SWEEP = List.of(
            new Keyframe(3, LIFT_DRAW),
            new Keyframe(SteveSwordAttack.LIFT_SWEEP.contactTick(), LIFT_CONTACT),
            new Keyframe(8, LIFT_FOLLOW),
            new Keyframe(14, RETURN_DRAW),
            new Keyframe(SteveSwordAttack.SWEEP_CONTACT_TICK, RETURN_CONTACT),
            new Keyframe(SteveSwordAttack.LIFT_SWEEP.followThroughTick(), SWEEP_FOLLOW));

    private static final List<Keyframe> ROLL_SLASH = List.of(
            new Keyframe(2.75F, ROLL_TUCK),
            new Keyframe(5.2F, ROLL_TUCK),
            new Keyframe(SteveSwordAttack.ROLL_END_TICK, ROLL_KNEEL),
            new Keyframe(SteveSwordAttack.ROLL_LOCK_TICK, ROLL_DRAW),
            new Keyframe(13.6F, ROLL_DRAW),
            new Keyframe(SteveSwordAttack.ROLL_SLASH.contactTick(), ROLL_CONTACT),
            new Keyframe(SteveSwordAttack.ROLL_SLASH.followThroughTick(), ROLL_FOLLOW));

    private static final List<Keyframe> MACE_SMASH = List.of(
            new Keyframe(1, MACE_IMPACT),
            new Keyframe(SteveSwordAttack.MACE_SMASH.followThroughTick(), MACE_FOLLOW));

    private HumanoidArm weaponArm = HumanoidArm.RIGHT;
    private float wristPitch;
    private float wristRoll;
    private float pistonExtension;
    private float dispenserPitch;
    private float dispenserHeight;
    private float dispenserDepth;

    SteveModel(ModelPart vanilla) {
        super(SteveRig.player(vanilla), false);
    }

    static float visibleAttackAge(SteveEntity entity, float partialTick) {
        float age = entity.swordAge(partialTick);
        if (age < 0) {
            return age;
        }
        // Equipment can arrive a frame before or after the attack metadata. The pearl's follow-through
        // intentionally continues with the sword back in hand.
        ItemStack hand = entity.getMainHandItem();
        boolean matches = switch (entity.swordAttack()) {
            case MACE_SMASH -> hand.is(Items.MACE);
            case AXE_CHOP -> hand.is(ItemTags.AXES);
            case ROD_CAST, ROD_REEL -> hand.is(Items.FISHING_ROD);
            case DISPENSER_VOLLEY -> hand.is(Items.DISPENSER);
            case PEARL_THROW -> hand.is(Items.ENDER_PEARL)
                    || age >= SteveSwordAttack.PEARL_THROW.contactTick() && hand.is(ItemTags.SWORDS);
            default -> hand.is(ItemTags.SWORDS);
        };
        return matches ? age : -1;
    }

    static float visibleStickyAge(SteveEntity entity, float partialTick) {
        if (!entity.getOffhandItem().is(Items.STICKY_PISTON) || !entity.getMainHandItem().is(ItemTags.SWORDS)) {
            return -1;
        }
        float age = entity.stickyPistonAge(partialTick);
        // The target escaped after the cut. There is no extended piston to draw back.
        return age >= SteveStickyPiston.RECOVER && entity.stickyPistonLimit() <= 0 ? -1 : age;
    }

    // Both the rig and the trail sample this clock. Footwork has no blade contact.
    record Motion(SteveSwordAttack attack, float age, int side, int abortAge,
                  SteveFootwork.Move move, float moveAge, float stickyAge, float extension) {
        static Motion footwork(SteveFootwork.Move move, float age, int side) {
            return new Motion(SteveSwordAttack.SINGLE, -1, side, -1, move, age, -1, 0);
        }

        static Motion sticky(float age, float extension) {
            float cut = age - SteveStickyPiston.SWORD_CONTACT + SteveSwordAttack.SINGLE.contactTick();
            return new Motion(SteveSwordAttack.SINGLE, cut, 0, -1, SteveFootwork.Move.NONE, -1, age, extension);
        }

        static Motion sample(SteveEntity entity, float partialTick) {
            float sticky = visibleStickyAge(entity, partialTick);
            if (sticky >= 0) {
                return sticky(sticky, SteveStickyPiston.extension(entity, sticky));
            }
            float age = visibleAttackAge(entity, partialTick);
            if (age < 0 && entity.getMainHandItem().is(ItemTags.SWORDS)
                    && entity.footworkMove() != SteveFootwork.Move.NONE) {
                return footwork(entity.footworkMove(), entity.footworkAge(partialTick), entity.footworkSide());
            }
            return new Motion(entity.swordAttack(), age, age >= 0 ? entity.swordStepSide() : 0,
                    age >= 0 ? entity.swordAbortAge() : -1, SteveFootwork.Move.NONE, -1, -1, 0);
        }
    }

    @Override
    public void setupAnim(SteveEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        restorePose();
        pistonExtension = 0;
        float vanillaSwing = attackTime;
        // The native swing packet remains for item hooks and observers. The rig supplies the visible slash.
        attackTime = 0;
        float partialTick = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
        Motion motion = Motion.sample(entity, partialTick);
        float age = motion.age;
        SteveSwordAttack attack = motion.attack;
        if ((attack == SteveSwordAttack.SPIN || attack == SteveSwordAttack.ROLL_SLASH) && age >= 0) {
            netHeadYaw = 0;
            headPitch = 0;
        }
        boolean building = entity.holdsPursuitPlank();
        crouching = entity.isCrouching();
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        attackTime = vanillaSwing;
        if (entity.isPhaseTransitioning()) {
            posePhaseTransition(entity.phaseTransitionAge(partialTick), entity.getMainArm());
            return;
        }
        if (entity.holdsVolleyDispenser()) {
            poseDispenser(age, entity.dispenserAim(partialTick).getX(), entity.dispenserRecoil(partialTick));
            return;
        }
        if (entity.isDrinkingPotion()) {
            poseDrink(ageInTicks, entity.getMainHandItem().is(Items.MILK_BUCKET));
            return;
        }
        float placement = entity.tacticalPoseAge(partialTick);
        boolean wind = entity.getMainHandItem().is(Items.WIND_CHARGE);
        if (placement >= 0 && (wind || building || entity.getMainHandItem().is(Items.COBWEB))) {
            poseTacticalItem(placement, wind, building);
            return;
        }
        if (building) {
            posePlank(vanillaSwing);
            return;
        }
        if (entity.holdsClutchBucket()) {
            poseBucket(entity.getMainHandItem().is(Items.BUCKET));
            return;
        }
        boolean eating = entity.isEatingGoldenApple();
        float pistonAge = entity.applePistonAge(partialTick);
        if (pistonAge >= 0 && entity.getOffhandItem().is(Items.PISTON)) {
            posePiston(pistonAge, ageInTicks, eating);
            return;
        }
        if (eating) {
            poseApple(ageInTicks);
            return;
        }
        if (entity.holdsMiningTool()) {
            poseMining(vanillaSwing);
            return;
        }
        if (entity.isMaceDiving() && (attack != SteveSwordAttack.MACE_SMASH || age < 0)) {
            poseMaceDive(entity.getMainArm());
            return;
        }
        poseSword(limbSwing, limbSwingAmount, entity.guardAmount(partialTick), entity.getMainArm(), motion);
    }

    void poseDispenser(float age, float pitch, float recoil) {
        float raised = SteveDispenserVolley.ease(age / SteveDispenserVolley.ASCENT_TICKS);
        float scale = SteveRenderer.PLAYER_SCALE;
        wristPitch = 0;
        wristRoll = 0;
        dispenserPitch = pitch;
        dispenserHeight = 1.501F - (float) SteveDispenserVolley.PROP_HEIGHT / scale + .145F * (1 - raised);
        dispenserDepth = (float) (-SteveDispenserVolley.PROP_FORWARD
                + SteveDispenserVolley.RECOIL_DISTANCE * recoil) / scale + .08F * (1 - raised);

        float side = (float) (SteveDispenserVolley.PROP_WIDTH * .5 + .02) / scale;
        braceHand(rightArm, -side * 16, dispenserHeight * 16, dispenserDepth * 16);
        braceHand(leftArm, side * 16, dispenserHeight * 16, dispenserDepth * 16);
        head.setRotation(pitch * Mth.DEG_TO_RAD * .72F + .06F, 0, 0);
        body.setRotation(-.08F * raised + .035F * recoil, 0, 0);
        rightLeg.setRotation(-.37F * raised, -.10F * raised, .13F * raised);
        leftLeg.setRotation(.06F - .27F * raised, .12F * raised, -.11F * raised);
        SteveRig.bend(rightLeg, .66F * raised);
        SteveRig.bend(leftLeg, .45F * raised);
        copyOuterPose();
    }

    private static void braceHand(ModelPart arm, float x, float y, float z) {
        float dx = x - arm.x;
        float dy = y - arm.y;
        float dz = z - arm.z;
        float horizontal = Mth.sqrt(dx * dx + dz * dz);
        float upper = arm.getChild(SteveRig.LOWER).y;
        float forearmToPalm = 5.2F;
        float length = Mth.clamp(Mth.sqrt(horizontal * horizontal + dy * dy),
                Math.abs(upper - forearmToPalm) + .01F, upper + forearmToPalm - .01F);
        float elbow = (float) Math.acos((length * length - upper * upper - forearmToPalm * forearmToPalm)
                / (2 * upper * forearmToPalm));
        float pitch = (float) (Mth.atan2(-horizontal, dy)
                - Mth.atan2(forearmToPalm * Mth.sin(elbow), upper + forearmToPalm * Mth.cos(elbow)));
        arm.setRotation(pitch, (float) Mth.atan2(-dx, -dz), 0);
        SteveRig.bend(arm, elbow);
    }

    void translateToDispenser(PoseStack stack) {
        stack.translate(0, dispenserHeight, dispenserDepth);
        stack.mulPose(Axis.XP.rotationDegrees(dispenserPitch));
    }

    void posePhaseTransition(float age, HumanoidArm dominant) {
        float shock = 1 - StevePhaseTransition.ease(age / StevePhaseTransition.ASCENT_START);
        float rise = StevePhaseTransition.ease((age - StevePhaseTransition.ASCENT_START) / 45F);
        float land = StevePhaseTransition.ease((age - StevePhaseTransition.IMPACT)
                / (StevePhaseTransition.LAND - StevePhaseTransition.IMPACT));
        float open = rise * (1 - land);
        float kneel = 4 * land * (1 - land);
        float charge = Mth.sin(age * .20F) * .04F * open;
        float side = dominant == HumanoidArm.RIGHT ? 1 : -1;
        weaponArm = dominant;
        wristPitch = 1.08F * land;
        wristRoll = .46F * land * side;

        body.setRotation(.19F * shock - .16F * open + .18F * kneel, 0, 0);
        head.setRotation(.19F * shock - .49F * open + .09F * kneel, 0, 0);
        rightArm.setRotation(-.25F * shock - .17F * open, -.24F * open, .13F + 1.38F * open + charge);
        leftArm.setRotation(-.25F * shock - .17F * open, .24F * open, -.13F - 1.38F * open - charge);
        var swordArm = getArm(dominant);
        swordArm.xRot -= .57F * land;
        swordArm.yRot -= .22F * land * side;
        rightLeg.setRotation(-.20F * open - .44F * kneel, 0, .07F + .22F * open);
        leftLeg.setRotation(-.15F * open - .44F * kneel, 0, -.07F - .22F * open);
        SteveRig.bend(rightArm, -.38F * shock - .16F * open - .40F * land);
        SteveRig.bend(leftArm, -.38F * shock - .16F * open - .40F * land);
        SteveRig.bend(rightLeg, .42F * kneel + .23F * open);
        SteveRig.bend(leftLeg, .42F * kneel + .20F * open);
        copyOuterPose();
    }

    float pistonExtension() {
        return pistonExtension;
    }

    Vector3f leftPistonGrip() {
        var pose = new PoseStack();
        translateToHand(HumanoidArm.LEFT, pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(-1 / 16.0F, .125F, -.625F);
        return pose.last().pose().transformPosition(new Vector3f());
    }

    void restorePose() {
        head.resetPose();
        body.resetPose();
        rightArm.resetPose();
        leftArm.resetPose();
        rightLeg.resetPose();
        leftLeg.resetPose();
    }

    void poseSword(float limbSwing, float limbSwingAmount, float guard, HumanoidArm dominant, Motion motion) {
        SteveSwordAttack attack = motion.attack;
        float age = motion.age;
        float stickyAge = motion.stickyAge;
        pistonExtension = motion.extension;
        if (stickyAge >= 0) {
            head.yRot = 0;
        }
        int stepSide = age >= 0 ? motion.side : 0;
        int abortAge = motion.abortAge;
        weaponArm = dominant;
        float walk = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);
        float phase = limbSwing * .6662F;
        float swing = Mth.cos(phase + (dominant == HumanoidArm.RIGHT ? 0 : Mth.PI));
        SwordPose carry = new SwordPose(.07F + .21F * walk, .20F + .09F * swing * walk,
                -.05F, .65F + .25F * walk * (1 - Mth.cos(phase * 2)), -.12F,
                new Arm(.12F + .16F * swing * walk, -.18F, .30F, -.91F),
                new Arm(-.22F - .72F * swing * walk, .10F, -.15F, -.72F),
                1.10F, .55F, 2.1F, -2.6F);

        float poseAge = abortAge < 0 ? age : Math.min(age, abortAge);
        float earlyRecovery = abortAge < 0 ? 0 : ease((age - abortAge) / SteveSwordAttack.EARLY_RECOVERY_TICKS);
        Sample sample;
        if (stickyAge >= 0) {
            // Both the long combo and the emergency push pass through the same neutral stance.
            sample = stickyAge < SteveStickyPiston.PREPARE_PUSH
                    ? samplePose(carry, carry, STICKY_PULL, stickyAge, 0, SteveStickyPiston.PREPARE_PUSH)
                    : samplePose(carry, carry, STICKY_PUSH, stickyAge, SteveStickyPiston.PREPARE_PUSH, SteveStickyPiston.END);
        } else if (motion.move != SteveFootwork.Move.NONE) {
            sample = footworkPose(carry, motion.move, motion.moveAge, motion.side);
        } else {
            sample = attackPose(carry, attack, poseAge);
        }
        float attackWeight = sample.weight * (1 - earlyRecovery);
        SwordPose pose = earlyRecovery == 0 ? sample.pose : sample.pose.blend(carry, earlyRecovery);

        float weight = Math.max(guard, attackWeight);
        float side = dominant == HumanoidArm.RIGHT ? 1 : -1;
        float drop = pose.drop * weight;
        float hipShift = pose.shift * weight;
        float step = stepSide == 0 ? 0 : attack.stepProgress(poseAge);
        float stepWidth = ease(step / .6F) * attackWeight;
        float roll = pose.roll * side * weight - stepSide * stepWidth * .16F;
        Quaternionf torso = new Quaternionf().rotationZYX(roll, pose.yaw * side * weight, pose.lean * weight);

        moveFromHip(body, torso, drop, hipShift, true);
        moveFromHip(head, torso, drop, hipShift, false);
        head.zRot += pose.roll * side * weight * .24F;
        applyArm(getArm(dominant), pose.weapon, side, weight, torso, drop, hipShift);
        Arm free = pose.free;
        if (stickyAge >= SteveStickyPiston.RELEASE && stickyAge < SteveStickyPiston.PREPARE_PUSH) {
            free = carry.free.blend(PISTON_TUCK, attackWeight);
        }
        applyArm(getArm(dominant.getOpposite()), free, side, weight, torso, drop, hipShift);
        if (stickyAge >= 0) {
            aimStickyArm(stickyAge);
        }
        wristPitch = pose.wristPitch * weight;
        wristRoll = pose.wristRoll * side * weight;

        float locomotion = walk * (1 - attackWeight);
        float weaponPhase = phase + (dominant == HumanoidArm.RIGHT ? 0 : Mth.PI);
        HumanoidArm other = dominant.getOpposite();
        boolean weaponFootLeads = stepSide == side;
        float outwardLift = footLift(step / .64F) * 3.0F * attackWeight;
        float trailingLift = footLift((step - .40F) / .60F) * 2.1F * attackWeight;
        float airborne = attack == SteveSwordAttack.SPIN
                ? footLift((poseAge - SteveSwordAttack.SPIN_START_TICK)
                        / (SteveSwordAttack.SPIN_END_TICK - SteveSwordAttack.SPIN_START_TICK)) * attackWeight
                : 0;
        poseLeg(getLeg(dominant), weaponPhase, pose.rearFoot, drop, locomotion, weight, side,
                (weaponFootLeads ? outwardLift : trailingLift) + 1.1F * airborne + sample.rearLift,
                stepSide * stepWidth * (weaponFootLeads ? .24F : .10F) + .16F * airborne * side + sample.rearRoll);
        poseLeg(getLeg(other), weaponPhase + Mth.PI, pose.frontFoot, drop, locomotion, weight, -side,
                (weaponFootLeads ? trailingLift : outwardLift) + 2.6F * airborne + sample.frontLift,
                stepSide * stepWidth * (weaponFootLeads ? .10F : .24F) - .12F * airborne * side + sample.frontRoll);

        if (attack == SteveSwordAttack.ROLL_SLASH && age >= 0 && age < SteveSwordAttack.ROLL_END_TICK) {
            float tuck = SteveSwordAttack.rollTuck(age);
            head.xRot += .63F * tuck;
            tuckLeg(rightLeg, tuck);
            tuckLeg(leftLeg, tuck);
        }
        copyOuterPose();
    }

    private static Sample footworkPose(SwordPose carry, SteveFootwork.Move move, float age, int side) {
        float duration = move.duration();
        float weight = ease(age / 1.8F) * ease((duration - age) / 2.0F);
        switch (move) {
            case PROBE, FEINT -> {
                // The toe lands before the sword peaks. Never reach the contact pose on a fake.
                boolean feint = move == SteveFootwork.Move.FEINT;
                float peak = feint ? 3.5F : 2.2F;
                float draw = ease(age / peak) * ease((duration - age) / (duration - peak));
                return new Sample(carry.blend(feint ? FEINT : PROBE, draw), weight, 0,
                        footLift(age / peak) * (feint ? 1.65F : 1.05F), 0, 0);
            }
            case SIDESTEP -> {
                // Two shuffle steps. Both feet are down on tick four, where Steve may reverse.
                float beat = Math.min(age, duration - 1) % 4 / 4;
                float lean = footLift(beat) * side;
                SwordPose sidestep = new SwordPose(.18F, .22F + lean * .19F, -.04F - lean * .17F,
                        1.55F + .48F * lean * lean, -.22F,
                        new Arm(-.30F, -.21F, .31F, -1.09F), new Arm(-.29F, .27F, -.41F, -.65F),
                        .78F, .27F, 1.44F, -2.15F);
                float lead = footLift(beat / .57F) * weight;
                float follow = footLift((beat - .43F) / .57F) * weight;
                return new Sample(carry.blend(sidestep, weight), weight,
                        (side > 0 ? lead : follow) * 1.85F, (side > 0 ? follow : lead) * 1.85F,
                        Math.abs(lean) * weight * (side > 0 ? .37F : .23F),
                        -Math.abs(lean) * weight * (side > 0 ? .23F : .37F));
            }
            case RETREAT -> {
                // Backpedal with the rear foot first, blade still between Steve and his opponent.
                float phase = Mth.clamp(age / (duration - 1), 0, 1) * Mth.TWO_PI;
                float stride = Mth.sin(phase);
                float lift = Mth.cos(phase) * weight;
                SwordPose retreat = new SwordPose(-.08F, .14F + stride * .12F, -.03F,
                        1.18F + .48F * stride * stride, .37F,
                        new Arm(-.69F, -.07F, .20F, -.88F), new Arm(-.09F, .15F, -.39F, -.67F),
                        .54F, .32F, .64F + stride * 4.1F, -.64F - stride * 4.1F);
                return new Sample(carry.blend(retreat, weight), weight,
                        Math.max(lift, 0) * 2.6F, Math.max(-lift, 0) * 2.6F, 0, 0);
            }
            case RUSH -> {
                // Keep the ordinary run cycle under the lunge so a contact can end it early.
                return new Sample(carry.blend(RUSH, weight), .10F * weight);
            }
            default -> { return new Sample(carry, 0); }
        }
    }

    private static void tuckLeg(ModelPart leg, float tuck) {
        leg.xRot = Mth.lerp(tuck, leg.xRot, -1.88F);
        SteveRig.bend(leg, Mth.lerp(tuck, leg.getChild(SteveRig.LOWER).xRot, 2.78F));
    }

    void poseTacticalItem(float age, boolean wind, boolean wall) {
        weaponArm = HumanoidArm.RIGHT;
        float duration = wind ? SteveEntity.WIND_CHARGE_TICKS : SteveEntity.PLACE_TICKS;
        float draw = ease(age / (duration * .55F));
        float reach = ease((age - duration * .55F) / (duration * .45F));
        float load = draw - reach;
        wristPitch = -.19F * load + .12F * reach;
        wristRoll = .10F * load;
        head.yRot *= 1 - .8F * draw;
        head.xRot = Mth.lerp(draw, head.xRot, wind ? 1.08F : wall ? .23F : .55F);
        body.setRotation(.08F * load + .19F * reach, .18F * load - .09F * reach, -.05F * load);
        // Draw toward the shoulder. The charge is punched down, the wall stacked upright.
        rightArm.setRotation(-.40F - (wind ? .93F : .34F) * load
                - (wind ? .03F : wall ? .93F : .57F) * reach, -.24F * load - .12F * reach, .22F + .26F * load);
        SteveRig.bend(rightArm, -.58F - .55F * load + .46F * reach);
        leftArm.setRotation(-.24F - .28F * load + .41F * reach, .13F, -.20F - .24F * draw);
        SteveRig.bend(leftArm, -.22F - .30F * load);
        SteveRig.bend(rightLeg, 0);
        SteveRig.bend(leftLeg, 0);
        copyOuterPose();
    }

    private void posePlank(float swing) {
        weaponArm = HumanoidArm.RIGHT;
        wristPitch = 0;
        wristRoll = 0;
        float reach = Mth.sin(Mth.PI * swing);
        rightArm.setRotation(-.42F - .64F * reach, -.18F, .22F);
        SteveRig.bend(rightArm, -.73F + .49F * reach);
        SteveRig.bend(leftArm, -.19F);
        SteveRig.bend(rightLeg, 0);
        SteveRig.bend(leftLeg, 0);
        copyOuterPose();
    }

    private void posePiston(float age, float ageInTicks, boolean eating) {
        weaponArm = HumanoidArm.RIGHT;
        wristPitch = 0;
        wristRoll = 0;
        pistonExtension = SteveApplePiston.extension(age);
        float raise = ease(age / 4.0F);
        head.yRot *= .25F;
        if (eating) {
            poseAppleHand(ageInTicks);
        } else {
            rightArm.setRotation(-.22F, -.15F, .24F);
            SteveRig.bend(rightArm, -.37F);
        }
        leftArm.setRotation(Mth.lerp(raise, .06F, -1.49F), .03F, -.08F);
        SteveRig.bend(leftArm, -.88F * raise * (1 - pistonExtension));
        SteveRig.bend(rightLeg, 0);
        SteveRig.bend(leftLeg, 0);
        copyOuterPose();
    }

    private void aimStickyArm(float age) {
        float aim = age < SteveStickyPiston.PREPARE_PUSH
                ? ease(age / (SteveStickyPiston.EXTEND - 1)) * ease((SteveStickyPiston.RELEASE + 2 - age) / 2)
                : ease((age - SteveStickyPiston.PREPARE_PUSH) / 5) * ease((SteveStickyPiston.END - age) / 4);
        if (aim <= 0) return;

        // Match the server's piston axis even as the shoulder turns and shifts with the torso.
        // leftPistonGrip transforms a (1, 6, -2) pixel palm offset from the elbow.
        float dx = SteveApplePiston.GRIP_OFFSET * 16 / SteveRenderer.PLAYER_SCALE - leftArm.x;
        float dy = (1.501F - SteveApplePiston.gripHeight(pistonExtension) / SteveRenderer.PLAYER_SCALE) * 16 - leftArm.y;
        float upper = leftArm.getChild(SteveRig.LOWER).y;
        float lower = Mth.sqrt(6 * 6 + 2 * 2);
        float reach = Mth.lerp(pistonExtension, 9.4F, 10.1F);
        float run = Mth.sqrt(Math.max(25, reach * reach - dy * dy));
        float depth = Mth.sqrt(Math.max(0, run * run + 1 - dx * dx));
        float yaw = (float) (Mth.atan2(1, run) - Mth.atan2(dx, depth));
        float elbow = -(float) Math.acos(Mth.clamp((run * run + dy * dy - upper * upper - lower * lower)
                / (2 * upper * lower), -1, 1));
        float pitch = (float) (Mth.atan2(-run, dy)
                - Mth.atan2(lower * Mth.sin(elbow), upper + lower * Mth.cos(elbow)));
        leftArm.setRotation(Mth.lerp(aim, leftArm.xRot, pitch),
                Mth.lerp(aim, leftArm.yRot, yaw), Mth.lerp(aim, leftArm.zRot, 0));
        SteveRig.bend(leftArm, Mth.lerp(aim, leftArm.getChild(SteveRig.LOWER).xRot,
                elbow + (float) Math.atan2(2, 6)));
    }

    private void poseApple(float age) {
        weaponArm = HumanoidArm.RIGHT;
        wristPitch = 0;
        wristRoll = 0;
        poseAppleHand(age);
        SteveRig.bend(leftArm, -.22F);
        SteveRig.bend(rightLeg, 0);
        SteveRig.bend(leftLeg, 0);
        copyOuterPose();
    }

    private void poseAppleHand(float age) {
        float bite = Mth.sin(age * 1.6F) * .09F;
        head.xRot = .17F + bite * .4F;
        rightArm.setRotation(-1.30F + bite, -.43F, -.11F);
        SteveRig.bend(rightArm, -1.38F - bite);
    }

    void poseDrink(float age, boolean milk) {
        float sip = .034F * Mth.sin(age * .68F);
        weaponArm = HumanoidArm.RIGHT;
        // Match the mouth to the edge of the stock item models, which have different heights.
        wristPitch = (milk ? -.25F : -.29F) + sip;
        wristRoll = .27F;
        head.xRot = -.29F + sip * .55F;
        head.yRot *= .22F;
        rightArm.setRotation((milk ? -1.28F : -1.18F) + sip, milk ? .05F : -.05F, milk ? .93F : .85F);
        SteveRig.bend(rightArm, -.65F - sip * .35F);
        SteveRig.bend(leftArm, -.13F);
        SteveRig.bend(rightLeg, 0);
        SteveRig.bend(leftLeg, 0);
        copyOuterPose();
    }

    void poseMaceDive(HumanoidArm dominant) {
        weaponArm = dominant;
        wristPitch = -.22F;
        wristRoll = .20F * (dominant == HumanoidArm.RIGHT ? 1 : -1);
        float side = dominant == HumanoidArm.RIGHT ? 1 : -1;
        Quaternionf torso = new Quaternionf().rotationZYX(-.07F * side, .15F * side, .42F);
        moveFromHip(body, torso, .6F, -.18F, true);
        moveFromHip(head, torso, .6F, -.18F, false);
        head.xRot = Math.max(.43F, head.xRot);
        applyArm(getArm(dominant), MACE_DIVE_WEAPON, side, 1, torso, .6F, -.18F);
        applyArm(getArm(dominant.getOpposite()), MACE_DIVE_FREE, side, 1, torso, .6F, -.18F);
        getLeg(dominant).xRot = -.32F;
        getLeg(dominant.getOpposite()).xRot = .21F;
        SteveRig.bend(getLeg(dominant), .48F);
        SteveRig.bend(getLeg(dominant.getOpposite()), .37F);
        copyOuterPose();
    }

    private void poseMining(float swing) {
        weaponArm = HumanoidArm.RIGHT;
        wristPitch = 0;
        wristRoll = 0;
        float strike = Mth.sin(Mth.PI * swing);
        rightArm.setRotation(-.48F + head.xRot * .75F - .95F * strike, -.13F, .17F);
        SteveRig.bend(rightArm, -.83F + .67F * strike);
        SteveRig.bend(leftArm, -.18F);
        SteveRig.bend(rightLeg, 0);
        SteveRig.bend(leftLeg, 0);
        copyOuterPose();
    }

    private void poseBucket(boolean poured) {
        weaponArm = HumanoidArm.RIGHT;
        wristPitch = 0;
        wristRoll = 0;
        head.xRot = Math.max(head.xRot, .50F);
        rightArm.setRotation(poured ? -.88F : -.49F, -.14F, .22F);
        SteveRig.bend(rightArm, poured ? -.22F : -.74F);
        SteveRig.bend(leftArm, -.14F);
        SteveRig.bend(rightLeg, 0);
        SteveRig.bend(leftLeg, 0);
        copyOuterPose();
    }

    private void copyOuterPose() {
        hat.copyFrom(head);
        jacket.copyFrom(body);
        SteveRig.copyLimb(rightArm, rightSleeve);
        SteveRig.copyLimb(leftArm, leftSleeve);
        SteveRig.copyLimb(rightLeg, rightPants);
        SteveRig.copyLimb(leftLeg, leftPants);
    }

    private static Sample attackPose(SwordPose carry, SteveSwordAttack attack, float age) {
        if (age < 0) {
            return new Sample(carry, 0);
        }
        List<Keyframe> frames = switch (attack) {
            case SINGLE -> SINGLE;
            case DOUBLE -> DOUBLE;
            case SIDE_STEP -> SIDE_STEP;
            case GUARD -> GUARD;
            case SPIN -> SPIN;
            case SLAM -> SLAM;
            case AXE_CHOP -> AXE_CHOP;
            case PEARL_THROW -> PEARL_THROW;
            case LIFT_SWEEP -> LIFT_SWEEP;
            case MACE_SMASH -> MACE_SMASH;
            case ROD_CAST -> ROD_CAST;
            case ROD_REEL -> ROD_REEL;
            case ROLL_SLASH -> ROLL_SLASH;
            case DISPENSER_VOLLEY -> List.of();
        };
        SwordPose previous = switch (attack) {
            case SPIN -> SWORD_GUARD;
            case MACE_SMASH -> MACE_IMPACT;
            case ROD_REEL -> ROD_EXTEND;
            default -> carry;
        };
        return samplePose(carry, previous, frames, age, 0, attack.durationTicks());
    }

    private static Sample samplePose(SwordPose carry, SwordPose previous, List<Keyframe> frames,
                                     float age, float start, float end) {
        float previousTick = start;
        for (Keyframe frame : frames) {
            if (age <= frame.tick) {
                float amount = ease((age - previousTick) / (frame.tick - previousTick));
                return new Sample(previous.blend(frame.pose, amount), previous == carry ? amount : 1);
            }
            previous = frame.pose;
            previousTick = frame.tick;
        }
        float recovery = ease((age - previousTick) / (end - previousTick));
        return new Sample(previous.blend(carry, recovery), 1 - recovery);
    }

    private static float footLift(float progress) {
        return Mth.sin(Mth.PI * Mth.clamp(progress, 0, 1));
    }

    private static void applyArm(ModelPart part, Arm arm, float side, float weight,
                                 Quaternionf torso, float drop, float shift) {
        part.setRotation(Mth.lerp(weight, part.xRot, arm.pitch),
                Mth.lerp(weight, part.yRot, arm.yaw * side), Mth.lerp(weight, part.zRot, arm.roll * side));
        moveFromHip(part, torso, drop, shift, true);
        SteveRig.bend(part, arm.elbow * weight);
    }

    private static void moveFromHip(ModelPart part, Quaternionf torso, float drop, float shift, boolean rotate) {
        Vector3f point = torso.transform(new Vector3f(part.x, part.y - HIP_Y, part.z));
        part.setPos(point.x, point.y + HIP_Y + drop, point.z + shift);
        if (rotate) {
            Vector3f angles = new Quaternionf(torso).rotateZYX(part.zRot, part.yRot, part.xRot)
                    .getEulerAnglesZYX(new Vector3f());
            part.setRotation(angles.x, angles.y, angles.z);
        }
    }

    private ModelPart getLeg(HumanoidArm side) {
        return side == HumanoidArm.RIGHT ? rightLeg : leftLeg;
    }

    private static void poseLeg(ModelPart leg, float phase, float stanceZ, float drop,
                                float locomotion, float weight, float side, float stepLift, float stepRoll) {
        float lift = Math.max(0, -Mth.cos(phase)) * 3.5F * locomotion + stepLift;
        float footZ = Mth.lerp(locomotion, stanceZ, Mth.sin(phase) * 5.1F);
        float footY = 11.65F - drop - lift;
        // Equal six-pixel segments. Keep the front foot on the same point through contact and follow-through.
        float lengthSquared = footY * footY + footZ * footZ;
        float knee = (float) Math.acos(Mth.clamp(lengthSquared / 72.0F - 1.0F, -1.0F, 1.0F));
        float hip = (float) Math.atan2(footZ, footY) - knee * .5F;
        leg.setPos(leg.x - side * .35F * weight, leg.y + drop, leg.z);
        leg.setRotation(Mth.lerp(weight, leg.xRot, hip), leg.yRot, leg.zRot + stepRoll);
        SteveRig.bend(leg, knee * weight);
    }

    @Override
    public void copyPropertiesTo(HumanoidModel<SteveEntity> model) {
        super.copyPropertiesTo(model);
        if (model.rightArm.hasChild(SteveRig.LOWER)) {
            SteveRig.copyLimb(rightArm, model.rightArm);
            SteveRig.copyLimb(leftArm, model.leftArm);
            SteveRig.copyLimb(rightLeg, model.rightLeg);
            SteveRig.copyLimb(leftLeg, model.leftLeg);
        }
    }

    @Override
    public void translateToHand(HumanoidArm side, PoseStack stack) {
        ModelPart upper = getArm(side);
        ModelPart lower = upper.getChild(SteveRig.LOWER);
        upper.translateAndRotate(stack);
        lower.translateAndRotate(stack);
        stack.translate(0, -lower.y / 16.0F, 0);
        if (side == weaponArm) {
            // Pivot the blade around the center of the palm, in shoulder coordinates.
            float x = side == HumanoidArm.RIGHT ? -1 / 16.0F : 1 / 16.0F;
            stack.translate(x, .55F, 0);
            stack.mulPose(new Quaternionf().rotationZYX(wristRoll, 0, wristPitch));
            stack.translate(-x, -.55F, 0);
        }
    }

    private static float ease(float value) {
        float t = Mth.clamp(value, 0.0F, 1.0F);
        return t * t * (3 - 2 * t);
    }

    private record Keyframe(float tick, SwordPose pose) {}
    private record Sample(SwordPose pose, float weight, float rearLift, float frontLift, float rearRoll, float frontRoll) {
        Sample(SwordPose pose, float weight) {
            this(pose, weight, 0, 0, 0, 0);
        }
    }

    private record Arm(float pitch, float yaw, float roll, float elbow) {
        Arm blend(Arm other, float alpha) {
            return new Arm(Mth.lerp(alpha, pitch, other.pitch), Mth.lerp(alpha, yaw, other.yaw),
                    Mth.lerp(alpha, roll, other.roll), Mth.lerp(alpha, elbow, other.elbow));
        }
    }

    private record SwordPose(float lean, float yaw, float roll, float drop, float shift,
                             Arm weapon, Arm free, float wristPitch, float wristRoll,
                             float rearFoot, float frontFoot) {
        SwordPose blend(SwordPose other, float alpha) {
            return new SwordPose(Mth.lerp(alpha, lean, other.lean), Mth.lerp(alpha, yaw, other.yaw),
                    Mth.lerp(alpha, roll, other.roll), Mth.lerp(alpha, drop, other.drop),
                    Mth.lerp(alpha, shift, other.shift), weapon.blend(other.weapon, alpha),
                    free.blend(other.free, alpha), Mth.lerp(alpha, wristPitch, other.wristPitch),
                    Mth.lerp(alpha, wristRoll, other.wristRoll), Mth.lerp(alpha, rearFoot, other.rearFoot),
                    Mth.lerp(alpha, frontFoot, other.frontFoot));
        }
    }
}
