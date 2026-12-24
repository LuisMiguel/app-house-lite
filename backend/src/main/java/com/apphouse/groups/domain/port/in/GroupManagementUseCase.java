package com.apphouse.groups.domain.port.in;

import com.apphouse.groups.domain.model.CreateGroupCommand;
import com.apphouse.groups.domain.model.Group;
import com.apphouse.groups.domain.model.GroupUserPage;
import com.apphouse.groups.domain.model.MoveGroupCommand;
import com.apphouse.groups.domain.model.UpdateGroupCommand;
import java.util.List;

/**
 * Puerto de entrada de gestión de grupos: CRUD, movimiento en el árbol, subárbol visible y
 * usuarios del grupo, siempre dentro del alcance del actor autenticado.
 */
public interface GroupManagementUseCase {

    Group createGroup(String actorEmail, CreateGroupCommand command);

    List<Group> listGroups(String actorEmail);

    Group getGroup(String actorEmail, Long groupId);

    Group updateGroup(String actorEmail, Long groupId, UpdateGroupCommand command);

    void deleteGroup(String actorEmail, Long groupId);

    Group moveGroup(String actorEmail, Long groupId, MoveGroupCommand command);

    List<Group> getVisibleSubtree(String actorEmail);

    GroupUserPage listGroupUsers(String actorEmail, Long groupId, int page, int size);
}
