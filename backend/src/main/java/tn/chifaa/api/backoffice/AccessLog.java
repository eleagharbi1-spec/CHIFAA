package tn.chifaa.api.backoffice;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tn.chifaa.api.security.CurrentUser;

/** B6 : chaque consultation, export ou suppression de données sensibles par l'équipe est journalisé. */
@Component
public class AccessLog {

    private final JdbcClient db;

    public AccessLog(JdbcClient db) {
        this.db = db;
    }

    /** Doit être appelé dans la même transaction que l'accès : pas d'accès sans trace. */
    public void record(String table, String recordRef, String action, String purpose) {
        db.sql("SELECT log_access(:staff, :table, :ref, :action, :purpose)")
                .param("staff", CurrentUser.staffId())
                .param("table", table)
                .param("ref", recordRef)
                .param("action", action)
                .param("purpose", purpose)
                .query((rs, n) -> 0).list();
    }
}
