package com.isac.bazar_solidario.controller;

import com.isac.bazar_solidario.dto.LojaResponse;
import com.isac.bazar_solidario.service.AnuncioService;
import com.isac.bazar_solidario.service.CatalogoQrBack4App;
import com.isac.bazar_solidario.service.LojaService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.NOT_FOUND;

class LojaCatalogoTest {
    private final LojaService lojas = mock(LojaService.class);
    private final AnuncioService anuncios = mock(AnuncioService.class);
    private final LojaController controller = new LojaController(lojas, anuncios, mock(CatalogoQrBack4App.class));

    @Test
    void usaVendedorDaLojaEAplicaLimiteDePaginacao() {
        when(lojas.obter(12L)).thenReturn(new LojaResponse(12L, "Brechó", null, null, null, null, null, null, 81L));

        controller.catalogo(12L, -1, 100);

        verify(anuncios).listarCatalogoDaLoja(81L,
                PageRequest.of(0, 24, Sort.by(Sort.Direction.DESC, "dataCriacao", "id")));
    }

    @Test
    void lojaInexistenteNaoConsultaAnuncios() {
        when(lojas.obter(12L)).thenThrow(new ResponseStatusException(NOT_FOUND));

        assertThrows(ResponseStatusException.class, () -> controller.catalogo(12L, 0, 12));
        verifyNoInteractions(anuncios);
    }
}
