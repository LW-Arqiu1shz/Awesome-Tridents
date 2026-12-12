package cn.blockforge.generated.awesometridents.mixin;

import cn.blockforge.generated.awesometridents.TridentRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

/**
 * 引雷击杀掉熟肉：被附魔引雷的武器击败、或被引雷召出的闪电劈死的生物，
 * 其战利品表掉落按烟熏炉配方把"生"转成"熟"（生牛肉→牛排、生猪排→熟猪排……）。
 *
 * <p>只改战利品表这一路（{@code dropFromLootTable} 里 {@code getRandomItems} 的产物消费者）：
 * 装备掉落（怪物拿着的东西）、经验、非食物掉落都不受影响；
 * 天气自然落雷杀死的生物也不会做熟（判定窗口见
 * {@link TridentRules#shouldCookDeathLoot}）。仅服务端执行。</p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDeathLootMixin {

    /**
     * 包住原版传给 getRandomItems 的战利品消费者：满足"引雷击杀"时，每一份产出先过一遍烟熏炉配方再掉落。
     * 原版方法本体照常执行，这里只替换落点，不重写任何掉落逻辑。
     */
    @WrapOperation(method = "dropFromLootTable",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V"))
    private void awesomeTridents$smokeMeatOnChannelingKill(LootTable table, LootParams params, long seed,
                                                           Consumer<ItemStack> consumer, Operation<Void> original,
                                                           @Local(argsOnly = true) DamageSource source) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level() instanceof ServerLevel level && TridentRules.shouldCookDeathLoot(level, source)) {
            Consumer<ItemStack> raw = consumer;
            consumer = stack -> TridentRules.emitCooked(level, stack, raw);
        }
        original.call(table, params, seed, consumer);
    }
}
