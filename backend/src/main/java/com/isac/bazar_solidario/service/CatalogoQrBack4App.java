package com.isac.bazar_solidario.service;

import com.isac.bazar_solidario.dto.AnuncioResponse;
import com.isac.bazar_solidario.dto.PageResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

@Service
public class CatalogoQrBack4App {
    private static final TypeReference<PageResponse<AnuncioResponse>> PAGINA = new TypeReference<>() {};
    private static final String CLASSE = "/classes/CatalogoQrIsac";

    private final ObjectMapper json = JsonMapper.builder().findAndAddModules().build();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final URI servidor;
    private final String appId;
    private final String masterKey;
    private final boolean habilitado;
    private final String namespace;

    public CatalogoQrBack4App(@Value("${ISAC_BACK4APP_QR_ENABLED:false}") boolean habilitado,
                             @Value("${ISAC_BACK4APP_URL:https://parseapi.back4app.com}") String servidor,
                             @Value("${ISAC_BACK4APP_APP_ID:}") String appId,
                             @Value("${ISAC_BACK4APP_MASTER_KEY:}") String masterKey,
                             @Value("${ISAC_BACK4APP_QR_NAMESPACE:}") String namespace) {
        this.habilitado = habilitado;
        this.servidor = URI.create(servidor.replaceAll("/+$", ""));
        this.appId = appId;
        this.masterKey = masterKey;
        if (!namespace.matches("[A-Za-z0-9_-]{0,40}")) {
            throw new IllegalArgumentException("Namespace inválido para o catálogo Back4App.");
        }
        this.namespace = namespace;
        if (habilitado && (appId.isBlank() || masterKey.isBlank() || this.servidor.getHost() == null
                || !("https".equals(this.servidor.getScheme()) || "127.0.0.1".equals(this.servidor.getHost()))
                || this.servidor.getUserInfo() != null || this.servidor.getQuery() != null || this.servidor.getFragment() != null)) {
            throw new IllegalArgumentException("Configure a integração privada do catálogo no Back4App.");
        }
    }

    public PageResponse<AnuncioResponse> publicarEConsultar(Long lojaId, PageResponse<AnuncioResponse> pagina) {
        if (!habilitado || (pagina.page() > 0 && pagina.content().isEmpty())) return pagina;
        String prefixo = namespace.isEmpty() ? "" : namespace + ":";
        String chave = prefixo + lojaId + ":" + pagina.page() + ":" + pagina.size();
        String busca = CLASSE + "?limit=1&where=" + URLEncoder.encode(
                json.writeValueAsString(Map.of("chave", chave)), StandardCharsets.UTF_8);
        String conteudo = json.writeValueAsString(pagina);
        var catalogo = Map.of("paginaJson", conteudo);

        JsonNode registro = procurar(busca);
        if (registro.isMissingNode() || registro.isNull()) {
            Resposta criacao = chamar("POST", CLASSE, Map.of("chave", chave, "catalogo", catalogo));
            if (!criacao.ok() && criacao.dados().path("code").asInt() != 137) throw indisponivel();
            registro = procurar(busca);
        }

        String id = registro.path("objectId").asText("");
        if (!id.matches("[A-Za-z0-9]{1,40}")) throw indisponivel();
        String caminho = CLASSE + "/" + id;
        if (!conteudo.equals(registro.path("catalogo").path("paginaJson").asText(""))) {
            if (!chamar("PUT", caminho, Map.of("catalogo", catalogo)).ok()) throw indisponivel();
            Resposta leitura = chamar("GET", caminho, null);
            if (!leitura.ok()) throw indisponivel();
            registro = leitura.dados();
        }

        // Uma atualização concorrente pode trocar a cópia após a leitura do estoque.
        // Responder só quando a versão publicada coincide com a página desta consulta.
        String publicado = registro.path("catalogo").path("paginaJson").asText("");
        if (!conteudo.equals(publicado)) throw indisponivel();
        return json.readValue(publicado, PAGINA);
    }

    private JsonNode procurar(String busca) {
        Resposta resposta = chamar("GET", busca, null);
        if (!resposta.ok() || !resposta.dados().path("results").isArray()) throw indisponivel();
        return resposta.dados().path("results").path(0);
    }

    private Resposta chamar(String metodo, String caminho, Object dados) {
        var requisicao = HttpRequest.newBuilder(URI.create(servidor + caminho))
                .timeout(Duration.ofSeconds(5))
                .header("X-Parse-Application-Id", appId)
                .header("X-Parse-Master-Key", masterKey)
                .header("Content-Type", "application/json")
                .method(metodo, dados == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(dados)));
        try {
            var resposta = http.send(requisicao.build(), HttpResponse.BodyHandlers.ofString());
            return new Resposta(resposta.statusCode(), json.readTree(resposta.body()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw indisponivel();
        } catch (IOException | RuntimeException e) {
            throw indisponivel();
        }
    }

    private static ResponseStatusException indisponivel() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Catálogo do brechó temporariamente indisponível.");
    }

    private record Resposta(int status, JsonNode dados) {
        boolean ok() { return status >= 200 && status < 300; }
    }
}
