package com.isac.bazar_solidario.service;

import com.isac.bazar_solidario.dto.AnuncioResponse;
import com.isac.bazar_solidario.dto.PageResponse;
import com.isac.bazar_solidario.model.enums.StatusAnuncio;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CatalogoQrBack4AppTest {
    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "ISAC_BACK4APP_REAL_TEST", matches = "true")
    void gravaELeNoBack4AppReal() {
        var integracao = new CatalogoQrBack4App(true, "https://parseapi.back4app.com",
                System.getenv("ISAC_BACK4APP_APP_ID"), System.getenv("ISAC_BACK4APP_MASTER_KEY"), "teste-automatizado");
        long lojaFicticia = -System.currentTimeMillis();
        var anuncio = new AnuncioResponse(15L, "Vestido fictício", "Homologação QR", new BigDecimal("80.00"), 1,
                StatusAnuncio.ATIVO, LocalDateTime.of(2026, 11, 30, 12, 0), null, null, List.of(), 0L, "DEMO-QR");
        var cheia = new PageResponse<>(List.of(anuncio), 0, 12, 1, 1, true, true);
        PageResponse<AnuncioResponse> vazia = new PageResponse<>(List.of(), 0, 12, 0, 0, true, true);
        assertEquals(15L, integracao.publicarEConsultar(lojaFicticia, cheia).content().getFirst().id());
        assertEquals(15L, integracao.publicarEConsultar(lojaFicticia, cheia).content().getFirst().id());
        assertTrue(integracao.publicarEConsultar(lojaFicticia, vazia).content().isEmpty());
    }

    @Test
    void gravaConsultaEAtualizaCatalogoSemDuplicar() throws Exception {
        var json = JsonMapper.builder().findAndAddModules().build();
        var dados = new AtomicReference<tools.jackson.databind.JsonNode>();
        var escritas = new AtomicInteger();
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/classes/CatalogoQrIsac", exchange -> {
            String chave = exchange.getRequestHeaders().getFirst("X-Parse-Master-Key");
            String resposta = "{}";
            int status = "teste-master".equals(chave) ? 200 : 401;
            if (status == 200 && "GET".equals(exchange.getRequestMethod())) {
                String objeto = dados.get() == null ? "" : "{\"objectId\":\"Teste01\",\"catalogo\":" + dados.get() + "}";
                resposta = exchange.getRequestURI().getQuery() == null ? objeto : "{\"results\":[" + objeto + "]}";
            } else if (status == 200) {
                dados.set(json.readTree(exchange.getRequestBody()).path("catalogo"));
                escritas.incrementAndGet();
            }
            byte[] corpo = resposta.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, corpo.length);
            try (var out = exchange.getResponseBody()) { out.write(corpo); }
        });
        servidor.start();
        try {
            var integracao = new CatalogoQrBack4App(true, "http://127.0.0.1:" + servidor.getAddress().getPort(), "teste-app", "teste-master", "");
            var anuncio = new AnuncioResponse(15L, "Vestido", "Exemplo", new BigDecimal("80.00"), 1,
                    StatusAnuncio.ATIVO, LocalDateTime.of(2026, 11, 30, 12, 0), null, null, List.of(), 0L, "DEMO");
            var cheia = new PageResponse<>(List.of(anuncio), 0, 12, 1, 1, true, true);
            PageResponse<AnuncioResponse> vazia = new PageResponse<>(List.of(), 0, 12, 0, 0, true, true);
            assertEquals(15L, integracao.publicarEConsultar(1L, cheia).content().getFirst().id());
            assertEquals(15L, integracao.publicarEConsultar(1L, cheia).content().getFirst().id());
            assertEquals(1, escritas.get());
            assertTrue(integracao.publicarEConsultar(1L, vazia).content().isEmpty());
            assertEquals(2, escritas.get());
            var recusada = new CatalogoQrBack4App(true, "http://127.0.0.1:" + servidor.getAddress().getPort(), "teste-app", "invalida", "");
            assertEquals(503, assertThrows(ResponseStatusException.class,
                    () -> recusada.publicarEConsultar(1L, cheia)).getStatusCode().value());
        } finally {
            servidor.stop(0);
        }
    }
}
