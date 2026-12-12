package cn.blockforge.generated.awesometridents.mixin.client;

import cn.blockforge.generated.awesometridents.TridentConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 三叉戟蓄力时不减速、可以疾跑。
 *
 * <p>26.x 用物品的 use_effects 组件做到这一点（纯服务端即可）；1.21.1 没有这个组件，
 * 移动减速写死在客户端 {@code LocalPlayer.aiStep}（蓄力时移动输入 ×0.2）和
 * {@code canStartSprinting}（蓄力时不能开始疾跑）里，所以这里在客户端把
 * "正在使用物品"对三叉戟当作否。只装在服务端时这一项不生效，其它功能不受影响。</p>
 *
 * <p>require = 0：注入点找不到时只是少了这一项效果，不会让游戏崩溃。</p>
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerTridentChargeMixin {

    @WrapOperation(method = {"aiStep", "canStartSprinting"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"),
            require = 0)
    private boolean awesomeTridents$tridentChargeKeepsSpeed(LocalPlayer self, Operation<Boolean> original) {
        boolean using = original.call(self);
        if (using && self.getUseItem().is(Items.TRIDENT)
                && TridentConfig.isEnabled(TridentConfig.Option.THROWING_AND_LOYALTY)) {
            return false;
        }
        return using;
    }
}
