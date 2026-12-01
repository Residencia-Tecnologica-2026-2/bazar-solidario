package com.isac.bazar_solidario.controller;

import com.isac.bazar_solidario.dto.AnuncioResponse;
import com.isac.bazar_solidario.dto.LojaAtualizacaoRequest;
import com.isac.bazar_solidario.dto.LojaResponse;
import com.isac.bazar_solidario.dto.PageResponse;
import com.isac.bazar_solidario.service.AnuncioService;
import com.isac.bazar_solidario.service.CatalogoQrBack4App;
import com.isac.bazar_solidario.service.LojaService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/lojas")
public class LojaController {

    private final LojaService lojaService;
    private final AnuncioService anuncioService;
    private final CatalogoQrBack4App catalogoQr;

    public LojaController(LojaService lojaService, AnuncioService anuncioService, CatalogoQrBack4App catalogoQr) {
        this.lojaService = lojaService;
        this.anuncioService = anuncioService;
        this.catalogoQr = catalogoQr;
    }

    @GetMapping
    public PageResponse<LojaResponse> listar(Pageable pageable) {
        return lojaService.listar(pageable);
    }

    @GetMapping("/{id}")
    public LojaResponse obter(@PathVariable Long id) {
        return lojaService.obter(id);
    }

    @GetMapping("/{id}/catalogo")
    public PageResponse<AnuncioResponse> catalogo(@PathVariable Long id,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "12") int size) {
        LojaResponse loja = lojaService.obter(id);
        PageRequest paginacao = PageRequest.of(Math.max(0, page), Math.min(24, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, "dataCriacao", "id"));
        return catalogoQr.publicarEConsultar(loja.id(), anuncioService.listarCatalogoDaLoja(loja.vendedorId(), paginacao));
    }

    @GetMapping("/me")
    public LojaResponse minhaLoja(Authentication authentication) {
        return lojaService.minhaLoja(authentication);
    }

    @PutMapping("/me")
    public LojaResponse atualizar(Authentication authentication,
                                 @Valid @RequestBody LojaAtualizacaoRequest request) {
        return lojaService.atualizar(authentication, request);
    }
}
