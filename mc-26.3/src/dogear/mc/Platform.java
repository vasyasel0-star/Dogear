package dogear.mc;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;

/** То немногое, что у Forge и Fabric различается. */
public interface Platform {
    Path configDir();
    InputConstants.Key boundKey(KeyMapping key);
    /** Канал общих заметок доступен (сервер с модом принял соединение). */
    boolean sharedAvailable();
    /** Отправить сообщение канала общих заметок на сервер. */
    void sharedSend(String json);
}
