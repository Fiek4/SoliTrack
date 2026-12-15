package com.solitrack.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class FlujoPorRolTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private static final String NUEVA = """
        {"titulo":"Sitio caído","descripcion":"No carga desde la mañana","categoria":"Hosting","servicio":"Hosting básico"}""";

    private JsonNode llamar(String metodo, String ruta, String token, String cuerpo, int esperado) throws Exception {
        var req = request(HttpMethod.valueOf(metodo), ruta).contentType(MediaType.APPLICATION_JSON);
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (cuerpo != null) req.content(cuerpo);
        String r = mvc.perform(req).andExpect(status().is(esperado)).andReturn()
            .getResponse().getContentAsString(StandardCharsets.UTF_8);
        return r.isEmpty() ? null : json.readTree(r);
    }

    private String login(String usuario) throws Exception {
        return llamar("POST", "/api/auth/login", null,
            "{\"usuario\":\"" + usuario + "\",\"clave\":\"1234\"}", 200).get("token").asText();
    }

    @Test
    void flujoCompletoDelCaso() throws Exception {
        String cliente = login("cliente"), admin = login("admin"), tecnico = login("tecnico");
        long idTecnico = llamar("GET", "/api/admin/tecnicos", admin, null, 200).get(0).get("id").asLong();

        JsonNode s = llamar("POST", "/api/cliente/solicitudes", cliente, NUEVA, 201);
        long id = s.get("id").asLong();
        assertEquals("Recibida", s.get("estado").asText());
        assertEquals(String.format("SOL-%04d", id), s.get("codigo").asText());
        String c = "/api/cliente/solicitudes/" + id;
        String a = "/api/admin/solicitudes/" + id;
        String t = "/api/tecnico/solicitudes/" + id;

        llamar("PUT", a + "/revisar", admin, null, 200);
        llamar("PUT", a + "/pedir-informacion", admin, "{\"texto\":\"¿Qué sitio es?\"}", 200);
        llamar("PUT", c + "/responder", cliente, "{\"texto\":\"El principal\"}", 200);
        llamar("PUT", a + "/categoria", admin, "{\"categoria\":\"Incidente técnico\"}", 200);
        llamar("PUT", a + "/prioridad", admin, "{\"prioridad\":\"Alta\"}", 200);
        llamar("GET", t, tecnico, null, 403);                      // todavía no es suya
        llamar("PUT", a + "/asignar", admin, "{\"tecnicoId\":" + idTecnico + "}", 200);

        JsonNode filtro = llamar("GET",
            "/api/admin/solicitudes?estado=Asignada&prioridad=Alta&tecnicoId=" + idTecnico, admin, null, 200);
        assertEquals(1, filtro.size());
        assertEquals(0, llamar("GET", "/api/admin/solicitudes?prioridad=Baja", admin, null, 200).size());

        llamar("PUT", t + "/iniciar", tecnico, null, 200);
        llamar("POST", t + "/comentarios", tecnico,
            "{\"texto\":\"Revisar DNS\",\"interno\":true,\"evidenciaUri\":\"foto.jpg\"}", 201);
        llamar("PUT", t + "/resolver", tecnico, "{\"texto\":\"DNS corregido\"}", 200);
        llamar("PUT", c + "/reabrir", cliente, "{\"texto\":\"Sigue fallando\"}", 200);
        llamar("PUT", t + "/resolver", tecnico, "{\"texto\":\"Ahora sí\"}", 200);
        llamar("PUT", c + "/confirmar", cliente, null, 200);
        assertEquals("Cerrada", llamar("PUT", a + "/cerrar", admin, null, 200).get("estado").asText());
        llamar("PUT", a + "/cancelar", admin, "{\"texto\":\"tarde\"}", 409);

        // El cliente ve todo el historial, pero no el comentario interno
        JsonNode delCliente = llamar("GET", c, cliente, null, 200);
        for (JsonNode com : delCliente.get("comentarios")) assertFalse(com.get("interno").asBoolean());
        assertEquals(13, delCliente.get("historial").size());
        assertEquals(1 + delCliente.get("comentarios").size(),
            llamar("GET", a, admin, null, 200).get("comentarios").size());

        llamar("DELETE", a, admin, null, 204);
        llamar("GET", a, admin, null, 404);
    }

    @Test
    void cadaRolSoloEntraASuZona() throws Exception {
        llamar("GET", "/api/cliente/solicitudes", null, null, 401);
        llamar("GET", "/api/admin/solicitudes", "token-falso", null, 401);
        llamar("GET", "/api/admin/solicitudes", login("cliente"), null, 403);
        llamar("GET", "/api/tecnico/solicitudes", login("admin"), null, 403);
        llamar("PUT", "/api/admin/solicitudes/1/cerrar", login("tecnico"), null, 403);
        llamar("POST", "/api/auth/login", null, "{\"usuario\":\"admin\",\"clave\":\"mala\"}", 401);

        // La lista de técnicos la puede pedir cualquier perfil con sesión
        llamar("GET", "/api/tecnicos", null, null, 401);
        JsonNode tecnicos = llamar("GET", "/api/tecnicos", login("cliente"), null, 200);
        assertEquals(2, tecnicos.size());
        for (JsonNode t : tecnicos) assertEquals("TECNICO", t.get("rol").asText());

        JsonNode sesion = llamar("POST", "/api/auth/login", null, "{\"usuario\":\"admin\",\"clave\":\"1234\"}", 200);
        assertNull(sesion.get("usuario").get("clave"));            // la clave nunca viaja
        String token = sesion.get("token").asText();
        llamar("POST", "/api/auth/logout", token, null, 204);
        llamar("GET", "/api/admin/solicitudes", token, null, 401);
    }

    @Test
    void clienteEditaSoloRecibidasYNoCreaInternos() throws Exception {
        String cliente = login("cliente"), admin = login("admin");
        llamar("POST", "/api/cliente/solicitudes", cliente, NUEVA.replace("Sitio caído", "abc"), 400);
        llamar("POST", "/api/cliente/solicitudes", cliente, NUEVA.replace("\"Hosting\"", "\"Inventada\""), 400);
        llamar("GET", "/api/admin/solicitudes?estado=Inventado", admin, null, 400);

        long id = llamar("POST", "/api/cliente/solicitudes", cliente, NUEVA, 201).get("id").asLong();
        String c = "/api/cliente/solicitudes/" + id;
        String a = "/api/admin/solicitudes/" + id;
        assertEquals("Sitio lento",
            llamar("PUT", c, cliente, NUEVA.replace("Sitio caído", "Sitio lento"), 200).get("titulo").asText());
        assertFalse(llamar("POST", c + "/comentarios", cliente, "{\"texto\":\"Hola\",\"interno\":true}", 201)
            .get("interno").asBoolean());
        llamar("PUT", a + "/cerrar", admin, null, 409);
        llamar("PUT", a + "/cancelar", admin, "{\"texto\":\"  \"}", 400);   // el motivo es obligatorio
        llamar("PUT", a + "/asignar", admin, "{\"tecnicoId\":1}", 400);     // el 1 es un cliente
        llamar("PUT", a + "/revisar", admin, null, 200);
        llamar("PUT", c, cliente, NUEVA, 409);
        llamar("DELETE", c, cliente, null, 204);
    }
}
