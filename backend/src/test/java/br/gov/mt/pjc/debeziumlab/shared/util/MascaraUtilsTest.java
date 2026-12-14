package br.gov.mt.pjc.debeziumlab.shared.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MascaraUtilsTest {

    @Test
    void mascaraValores() {
        assertEquals("lab_••••", MascaraUtils.mascarar("lab_cdc_senha"));
        assertEquals("••••", MascaraUtils.mascarar("curta"));
        assertNull(MascaraUtils.mascarar((String) null));
    }

    @Test
    void reconheceChavesSensiveis() {
        assertTrue(MascaraUtils.sensivel("database.password"));
        assertTrue(MascaraUtils.sensivel("senha"));
        assertFalse(MascaraUtils.sensivel("database.user"));
    }

    @Test
    void mascaraSenhaNoJsonDoConnectENoSql() {
        String json = "{\"database.user\":\"lab_cdc\",\"database.password\":\"lab_cdc_senha\"}";
        String mascarado = MascaraUtils.mascararTexto(json);
        assertFalse(mascarado.contains("lab_cdc_senha"));
        assertTrue(mascarado.contains("\"database.user\":\"lab_cdc\""));
        assertFalse(MascaraUtils.mascararSql("CREATE ROLE x LOGIN PASSWORD 'segredo123'").contains("segredo123"));
    }

    @Test
    void truncaTextoLongo() {
        assertTrue(MascaraUtils.truncar("x".repeat(5000)).length() < 4100);
    }
}
