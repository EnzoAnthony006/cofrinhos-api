package com.enzoanthonydev.cofrinhos.cofrinhos_api.adapters.inbound.outbound.persistence;

import com.enzoanthonydev.cofrinhos.cofrinhos_api.application.gamificacao.AportesProcessadosRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class AportesProcessadosRepositoryAdapter implements AportesProcessadosRepository {

    private static final String INSERIR_SE_NAO_EXISTIR = """
            INSERT INTO aportes_processados (aporte_id, processado_em)
            VALUES (?, now())
            ON CONFLICT (aporte_id) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;

    public AportesProcessadosRepositoryAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean registrar(UUID aporteId) {
        int linhasInseridas = jdbcTemplate.update(INSERIR_SE_NAO_EXISTIR, aporteId);
        return linhasInseridas == 1;
    }
}
