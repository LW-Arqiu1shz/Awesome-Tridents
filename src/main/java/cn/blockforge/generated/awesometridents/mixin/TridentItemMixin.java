package cn.blockforge.generated.awesometridents.mixin;

import cn.blockforge.generated.awesometridents.RiptidePathAccess;
import cn.blockforge.generated.awesometridents.TridentConfig;
import cn.blockforge.generated.awesometridents.TridentRules;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


/**
 * 三叉戟物品改造：
 * <ul>
 *   <li>蓄力投掷不再消耗三叉戟本体，改为发射一枚“弹射物复制体”；</li>
 *   <li>投掷后进入 2 秒冷却，忠诚每级 -0.5 秒（冷却写在 custom_data，原版客户端兼容）；</li>
 *   <li>携带水桶（快捷栏/副手）视为在水中/雨中 → 陆地可用水桶发动激流；</li>
 *   <li>激流发动时手部泛起蓝色光效（服务端粒子，所有客户端可见）。</li>
 * </ul>
 */
@Mixin(TridentItem.class)
public abstract class TridentItemMixin {

    /** 三叉戟蓄力不降低移动速度，并允许保持疾跑。组件会随物品栏同步，纯服务端安装也生效。 */
    private static final UseEffects AWESOME_TRIDENTS$FULL_SPEED_USE = new UseEffects(true, true, 1.0F);

    /** 冷却期间禁止开始蓄力；成功开始时只给当前三叉戟写入全速使用效果。 */
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void awesomeTridents$blockChargingOnCooldown(Level level, Player player, InteractionHand hand,
                                                         CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack stack = player.getItemInHand(hand);
        if (TridentConfig.isEnabled(TridentConfig.Option.THROWING_AND_LOYALTY)) {
            if (TridentRules.isOnCooldown(stack, level)) {
                cir.setReturnValue(InteractionResult.FAIL);
                return;
            }
            stack.set(DataComponents.USE_EFFECTS, AWESOME_TRIDENTS$FULL_SPEED_USE);
        } else if (AWESOME_TRIDENTS$FULL_SPEED_USE.equals(stack.get(DataComponents.USE_EFFECTS))) {
            // 若玩家先前开启过选项，关闭后清除本模组写入的临时使用组件，避免残留全速蓄力。
            stack.remove(DataComponents.USE_EFFECTS);
        }
    }

    /** 激流水源判定：在水里/雨中，或快捷栏/副手有水桶。 */
    @WrapOperation(method = {"use", "releaseUsing"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isInWaterOrRain()Z"))
    private boolean awesomeTridents$bucketFeedsRiptide(Player player, Operation<Boolean> original) {
        if (original.call(player)) {
            return true;
        }
        return TridentConfig.isEnabled(TridentConfig.Option.RIPTIDE_BUCKET_SELF) && TridentRules.carriesWaterBucket(player);
    }

    /**
     * 投掷不消耗自身：原版此处是 stack.consumeAndReturn(1, player)（扣一个本体给弹射物），
     * 改为直接给弹射物一份副本，手上三叉戟保持不动，并写入投掷冷却。
     */
    @WrapOperation(method = "releaseUsing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;consumeAndReturn(ILnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack awesomeTridents$throwWithoutConsuming(ItemStack stack, int count, LivingEntity user,
                                                            Operation<ItemStack> original) {
        if (!TridentConfig.isEnabled(TridentConfig.Option.THROWING_AND_LOYALTY)) {
            return original.call(stack, count, user);
        }
        Level level = user.level();
        if (!level.isClientSide() && user instanceof Player player && !player.hasInfiniteMaterials()) {
            TridentRules.startThrowCooldown(level, stack);
        }
        return stack.copyWithCount(count);
    }

    /** 激流启动瞬间：蓝光辉光。 */
    @WrapOperation(method = "releaseUsing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;startAutoSpinAttack(IFLnet/minecraft/world/item/ItemStack;)V"))
    private void awesomeTridents$riptideGlow(Player player, int duration, float strength, ItemStack stack,
                                             Operation<Void> original) {
        if (TridentConfig.isEnabled(TridentConfig.Option.RIPTIDE)) {
            if (player instanceof RiptidePathAccess path) {
                path.awesomeTridents$beginRiptidePath(player.position());
            }
        }
        original.call(player, duration, strength, stack);
        if (TridentConfig.isEnabled(TridentConfig.Option.RIPTIDE) && player.level() instanceof ServerLevel) {
            TridentRules.emitRiptideGlow(player);
        }
    }

    // 只在激流分支起跳完成后同步。单人房主已在本地执行同一次 push。
    @Inject(method = "releaseUsing", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;)V"))
    private void awesomeTridents$syncRiptideMotion(ItemStack stack, Level level, LivingEntity user, int timeLeft,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (user instanceof ServerPlayer player && !player.isInWaterOrRain()
                && TridentConfig.isEnabled(TridentConfig.Option.RIPTIDE_BUCKET_SELF)
                && !player.level().getServer().isSingleplayerOwner(player.nameAndId())) {
            TridentRules.syncSpinMovement(player);
        }
    }
}
