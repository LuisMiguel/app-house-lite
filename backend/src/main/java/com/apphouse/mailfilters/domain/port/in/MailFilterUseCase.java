package com.apphouse.mailfilters.domain.port.in;

import com.apphouse.mailfilters.domain.model.CreateMailFilterCommand;
import com.apphouse.mailfilters.domain.model.MailFilterAccountOption;
import com.apphouse.mailfilters.domain.model.MailFilterLimits;
import com.apphouse.mailfilters.domain.model.MailFilterQuery;
import com.apphouse.mailfilters.domain.model.MailFilterView;
import com.apphouse.mailfilters.domain.model.MailFilterViewPage;
import com.apphouse.mailfilters.domain.model.MailMatchPage;
import com.apphouse.mailfilters.domain.model.UpdateMailFilterCommand;
import java.util.List;

/**
 * Puerto de entrada de gestión de filtros de correo: CRUD, activación/desactivación, vista previa
 * de coincidencias y catálogo de procesadores dentro del alcance y roles del actor.
 */
public interface MailFilterUseCase {

    MailFilterView createFilter(String actorEmail, CreateMailFilterCommand command);

    MailFilterViewPage listFilters(String actorEmail, MailFilterQuery query);

    MailFilterView getFilter(String actorEmail, Long id);

    MailFilterView updateFilter(
            String actorEmail, Long id, UpdateMailFilterCommand command);

    MailFilterView activateFilter(String actorEmail, Long id);

    MailFilterView deactivateFilter(String actorEmail, Long id);

    void deleteFilter(String actorEmail, Long id);

    MailMatchPage findMatches(String actorEmail, Long id, int page, int size);

    List<String> listProcessors(String actorEmail);

    List<MailFilterAccountOption> listAccountOptions(String actorEmail);

    MailFilterLimits getLimits(String actorEmail);
}
