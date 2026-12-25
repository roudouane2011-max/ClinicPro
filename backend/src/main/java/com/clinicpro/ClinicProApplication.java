package com.clinicpro;

import com.clinicpro.backup.RestoreOnStart;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ClinicProApplication {
    public static void main(String[] args) {
        // Item 8: a restore staged by POST /api/admin/backup/import is applied
        // HERE, before Spring opens the database — plain java.nio swap with
        // the previous data kept as a safety copy. Never throws: on any
        // problem the app starts on its existing data (see RestoreOnStart).
        RestoreOnStart.applyPendingRestore(RestoreOnStart.resolveDataDir());
        SpringApplication.run(ClinicProApplication.class, args);
    }
}
