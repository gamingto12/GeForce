package me.gamingto12.geforce.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import lombok.NonNull;
import me.gamingto12.api.minecraft.command.HexalonCommand;
import me.gamingto12.api.minecraft.command.annotation.CommandParameters;
import me.gamingto12.geforce.GeForce;
import me.gamingto12.geforce.model.StaffChatEvent;
import net.kyori.adventure.key.Namespaced;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

@CommandParameters(name = "staff",
        description = "Sends a message to online staff",
        usage = "/<command> <message>",
        aliases = {"o", "staffchat", "sc"},
        permission = "geforce.staff")
public final class StaffChatCommand extends HexalonCommand<GeForce>
{
    private static final @NonNull Namespaced SOURCE_KEY = Objects.requireNonNull(NamespacedKey.fromString("staffcmd", GeForce.getInstance()));

    @Override
    public void build(LiteralArgumentBuilder<CommandSourceStack> root)
    {
        root.then(argument("message", StringArgumentType.greedyString())
                .executes(executes(ctx ->
                {
                    final CommandSender sender = sender(ctx);
                    final String rawMessage = StringArgumentType.getString(ctx, "message");
                    final String senderName = sender.getName();
                    final Component senderDisplay = sender instanceof Player player ? player.displayName() : Component.text(senderName);

                    new StaffChatEvent(false, sender, senderDisplay, senderName,
                            Component.text(rawMessage), SOURCE_KEY).callEvent();
                })));
    }
}
