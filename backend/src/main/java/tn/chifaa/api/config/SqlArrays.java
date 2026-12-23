package tn.chifaa.api.config;

import java.util.Collection;

import org.springframework.jdbc.core.support.AbstractSqlTypeValue;

/**
 * Tableau SQL text[] à passer en paramètre nommé.
 *
 * <p>Un tableau ou une liste Java passés directement seraient développés en
 * « a, b, c » par Spring, ce qui casserait l'appel des fonctions SQL.</p>
 */
public final class SqlArrays {

    private SqlArrays() {
    }

    public static AbstractSqlTypeValue text(Collection<String> values) {
        String[] array = values.toArray(String[]::new);
        return new AbstractSqlTypeValue() {
            @Override
            protected Object createTypeValue(java.sql.Connection con, int sqlType, String typeName)
                    throws java.sql.SQLException {
                return con.createArrayOf("text", array);
            }
        };
    }
}
