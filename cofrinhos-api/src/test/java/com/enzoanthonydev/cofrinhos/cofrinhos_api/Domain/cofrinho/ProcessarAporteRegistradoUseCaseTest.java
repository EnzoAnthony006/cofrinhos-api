package com.enzoanthonydev.cofrinhos.cofrinhos_api.Domain.cofrinho;

import com.enzoanthonydev.cofrinhos.cofrinhos_api.Domain.CategoriaInvestimento;
import com.enzoanthonydev.cofrinhos.cofrinhos_api.Domain.StatusCofrinho;
import com.enzoanthonydev.cofrinhos.cofrinhos_api.Domain.gamificacao.PerfilXP;
import com.enzoanthonydev.cofrinhos.cofrinhos_api.Domain.gamificacao.Streak;
import com.enzoanthonydev.cofrinhos.cofrinhos_api.application.aporte.AporteRegistradoEvent;
import com.enzoanthonydev.cofrinhos.cofrinhos_api.application.gamificacao.AportesProcessadosRepository;
import com.enzoanthonydev.cofrinhos.cofrinhos_api.application.gamificacao.PerfilXPRepository;
import com.enzoanthonydev.cofrinhos.cofrinhos_api.application.gamificacao.ProcessarAporteRegistradoUseCase;
import com.enzoanthonydev.cofrinhos.cofrinhos_api.application.gamificacao.RankingXPRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProcessarAporteRegistradoUseCaseTest {

    @Mock
    private PerfilXPRepository perfilXPRepository;

    @Mock
    private RankingXPRepository rankingXPRepository;

    @Mock
    private AportesProcessadosRepository aportesProcessadosRepository;

    private ProcessarAporteRegistradoUseCase useCase() {
        return new ProcessarAporteRegistradoUseCase(perfilXPRepository, rankingXPRepository, aportesProcessadosRepository);    }
    @BeforeEach
    void configurarPortaDeAportesProcessados() {
        lenient().when(aportesProcessadosRepository.registrar(any())).thenReturn(true);
    }

    @Test
    void deveIniciarNovoPerfilEDarPrimeiroXpQuandoUsuarioAindaNaoTemPerfil() {
        UUID usuarioId = UUID.randomUUID();
        when(perfilXPRepository.buscarPorUsuarioId(usuarioId)).thenReturn(Optional.empty());

        AporteRegistradoEvent evento = new AporteRegistradoEvent(
                UUID.randomUUID(), UUID.randomUUID(), usuarioId,
                new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 10, 0),
                StatusCofrinho.ATIVO, CategoriaInvestimento.ECONOMIA
        );

        useCase().executar(evento);

        ArgumentCaptor<PerfilXP> captor = ArgumentCaptor.forClass(PerfilXP.class);
        verify(perfilXPRepository).salvar(captor.capture());

        PerfilXP perfilSalvo = captor.getValue();
        assertEquals(usuarioId, perfilSalvo.getUsuarioId());
        assertEquals(1, perfilSalvo.getStreakGlobal().getSequenciaAtual());
        assertEquals(25, perfilSalvo.getXpTotal());
        verify(rankingXPRepository).atualizarXP(usuarioId, 25);
    }

    @Test
    void deveAtualizarPerfilExistenteAcumulandoXpEStreak() {
        UUID usuarioId = UUID.randomUUID();
        Streak streakExistente = Streak.reconstruir(3, 3, LocalDate.of(2026, 1, 1));
        PerfilXP perfilExistente = PerfilXP.reconstruir(usuarioId, 100, streakExistente);

        when(perfilXPRepository.buscarPorUsuarioId(usuarioId)).thenReturn(Optional.of(perfilExistente));

        AporteRegistradoEvent evento = new AporteRegistradoEvent(
                UUID.randomUUID(), UUID.randomUUID(), usuarioId,
                new BigDecimal("50"), LocalDateTime.of(2026, 1, 5, 9, 0),
                StatusCofrinho.ATIVO, CategoriaInvestimento.ECONOMIA
        );

        useCase().executar(evento);

        ArgumentCaptor<PerfilXP> captor = ArgumentCaptor.forClass(PerfilXP.class);
        verify(perfilXPRepository).salvar(captor.capture());

        PerfilXP perfilSalvo = captor.getValue();
        assertEquals(4, perfilSalvo.getStreakGlobal().getSequenciaAtual());
        assertEquals(135, perfilSalvo.getXpTotal());
        verify(rankingXPRepository).atualizarXP(usuarioId, 135);
    }

    @Test
    void naoDeveFalharQuandoAtualizacaoDoRankingLancarExcecao() {
        UUID usuarioId = UUID.randomUUID();
        when(perfilXPRepository.buscarPorUsuarioId(usuarioId)).thenReturn(Optional.empty());
        doThrow(new RuntimeException("redis indisponivel"))
                .when(rankingXPRepository).atualizarXP(any(UUID.class), anyInt());

        AporteRegistradoEvent evento = new AporteRegistradoEvent(
                UUID.randomUUID(), UUID.randomUUID(), usuarioId,
                new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 10, 0),
                StatusCofrinho.ATIVO, CategoriaInvestimento.ECONOMIA
        );

        assertDoesNotThrow(() -> useCase().executar(evento));

        verify(perfilXPRepository).salvar(any(PerfilXP.class));
    }
    @Test
    void naoDeveSomarXpDuasVezesQuandoEventoForRepetido() {
        UUID usuarioId = UUID.randomUUID();
        UUID aporteId = UUID.randomUUID();
        when(aportesProcessadosRepository.registrar(aporteId)).thenReturn(true, false);
        when(perfilXPRepository.buscarPorUsuarioId(usuarioId)).thenReturn(Optional.empty());

        AporteRegistradoEvent evento = new AporteRegistradoEvent(
                aporteId, UUID.randomUUID(), usuarioId,
                new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 10, 0),
                StatusCofrinho.ATIVO, CategoriaInvestimento.ECONOMIA
        );

        ProcessarAporteRegistradoUseCase useCase = useCase();
        useCase.executar(evento);
        useCase.executar(evento);

        verify(perfilXPRepository, times(1)).salvar(any(PerfilXP.class));
        verify(rankingXPRepository, times(1)).atualizarXP(eq(usuarioId), anyInt());
    }

    @Test
    void naoDeveTocarEmPerfilNemRankingQuandoAporteJaFoiProcessado() {
        AporteRegistradoEvent evento = new AporteRegistradoEvent(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("100"), LocalDateTime.of(2026, 1, 1, 10, 0),
                StatusCofrinho.ATIVO, CategoriaInvestimento.ECONOMIA
        );
        when(aportesProcessadosRepository.registrar(evento.aporteId())).thenReturn(false);

        useCase().executar(evento);

        verifyNoInteractions(perfilXPRepository, rankingXPRepository);
    }
}
