package com.apphouse.mailfilters.domain.model;

import java.util.Objects;

/**
 * Cambio solicitado sobre la contraseña de procesado de un filtro: conservar la actual, eliminarla
 * o sustituirla por un valor nuevo. Todos los valores redactan la contraseña en {@code toString}.
 */
public sealed interface ProcessorPasswordChange
        permits ProcessorPasswordChange.Keep,
                ProcessorPasswordChange.Clear,
                ProcessorPasswordChange.Replace {

    ProcessorPasswordChange KEEP = new Keep();
    ProcessorPasswordChange CLEAR = new Clear();

    static ProcessorPasswordChange replace(ProcessorPassword password) {
        return new Replace(password);
    }

    static ProcessorPasswordChange replace(String password) {
        return new Replace(new ProcessorPassword(password));
    }

    record Keep() implements ProcessorPasswordChange {
        @Override
        public String toString() {
            return "KEEP";
        }
    }

    record Clear() implements ProcessorPasswordChange {
        @Override
        public String toString() {
            return "CLEAR";
        }
    }

    record Replace(ProcessorPassword password) implements ProcessorPasswordChange {

        public Replace {
            Objects.requireNonNull(password, "Processor password is required");
        }

        @Override
        public String toString() {
            return "REPLACE[password=REDACTED]";
        }
    }
}
