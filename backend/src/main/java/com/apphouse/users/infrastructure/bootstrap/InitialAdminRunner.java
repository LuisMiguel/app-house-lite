package com.apphouse.users.infrastructure.bootstrap;

import com.apphouse.users.domain.port.in.InitialAdminUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Ejecuta el bootstrap del administrador inicial al arrancar, dentro de una transacción única.
 * Cualquier fallo revierte la creación completa (usuario y roles) y detiene el arranque.
 */
public class InitialAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialAdminRunner.class);

    private final InitialAdminUseCase initialAdminUseCase;
    private final TransactionTemplate transactionTemplate;
    private final String initialAdminEmail;

    public InitialAdminRunner(
            InitialAdminUseCase initialAdminUseCase,
            PlatformTransactionManager transactionManager,
            String initialAdminEmail) {
        this.initialAdminUseCase = initialAdminUseCase;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.initialAdminEmail = initialAdminEmail;
    }

    @Override
    public void run(ApplicationArguments args) {
        transactionTemplate.executeWithoutResult(
                status -> initialAdminUseCase.ensureInitialAdmin(initialAdminEmail));
        log.info("Initial admin bootstrap completed");
    }
}
