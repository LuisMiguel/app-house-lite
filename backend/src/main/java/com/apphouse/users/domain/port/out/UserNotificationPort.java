package com.apphouse.users.domain.port.out;

import com.apphouse.users.domain.model.User;
import java.util.List;

/**
 * Puerto de salida de notificaciones por correo de la administración de usuarios. Las
 * implementaciones no propagan fallos de envío.
 */
public interface UserNotificationPort {

    void sendApprovalNotice(User user);

    void sendPendingUserNotice(User pendingUser, List<User> adminRecipients);
}
