package com.enzoanthonydev.cofrinhos.cofrinhos_api.application.gamificacao;

import com.enzoanthonydev.cofrinhos.cofrinhos_api.Domain.gamificacao.PerfilXP;


import java.util.UUID;

public interface PerfilXPRepository {

    boolean registrar(UUID aporteId);
}