package com.rakku.zombieapocalypseutilities.command;

import com.mojang.brigadier.CommandDispatcher;
import com.rakku.zombieapocalypseutilities.ZombieApocalypseUtilities;
import com.rakku.zombieapocalypseutilities.core.InfoText;
import com.rakku.zombieapocalypseutilities.core.ZauConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /zau info}: mod version and which modules are on. Open to every player (permission level 0). */
@EventBusSubscriber(modid = ZombieApocalypseUtilities.MOD_ID)
public final class ZauCommand {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("zau")
            .then(Commands.literal("info").executes(ctx -> {
                String version = ModList.get().getModContainerById(ZombieApocalypseUtilities.MOD_ID)
                    .map(c -> c.getModInfo().getVersion().toString()).orElse("?");
                for (String line : InfoText.lines(version, ZauConfig::isEnabled)) {
                    ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                }
                return 1;
            })));
    }

    private ZauCommand() {}
}
