"""
Motor de análise de risco comportamental do SeuPix.

Analisa padrões de comportamento para detectar fraudes em transações Pix.
Histórias relacionadas: US14
"""

import logging
from datetime import datetime
from decimal import Decimal
from typing import Optional

logger = logging.getLogger(__name__)


class RiskScorer:
    """
    Motor de scoring de risco para transações Pix.

    Fatores de risco analisados:
    1. Valor da transação (desvio do padrão do usuário)
    2. Horário da transação (transações noturnas têm maior risco)
    3. Frequência de transações recentes
    4. Destinatário novo vs. conhecido
    5. Padrões comportamentais do usuário
    """

    # Limites de risco por fator
    HIGH_AMOUNT_THRESHOLD = Decimal("5000.00")
    NIGHT_HOURS = range(22, 24)  # 22h-23h
    EARLY_HOURS = range(0, 6)    # 0h-6h
    MAX_TRANSACTIONS_PER_HOUR = 5

    async def calculate_composite_score(
        self,
        sender_user_id: str,
        receiver_pix_key: str,
        amount: Decimal,
        timestamp: datetime
    ) -> float:
        """
        Calcula score composto de risco.

        @param sender_user_id: ID do remetente
        @param receiver_pix_key: Chave Pix do destinatário
        @param amount: Valor da transação
        @param timestamp: Momento da transação
        @return: Score entre 0.0 (sem risco) e 1.0 (risco máximo)
        """
        scores = []

        # Fator 1: Análise do valor
        amount_score = self._score_amount(amount)
        scores.append(('amount', amount_score, 0.3))

        # Fator 2: Análise do horário
        time_score = self._score_time(timestamp)
        scores.append(('time', time_score, 0.2))

        # Fator 3: Análise de frequência (simulado)
        frequency_score = await self._score_frequency(sender_user_id)
        scores.append(('frequency', frequency_score, 0.25))

        # Fator 4: Destinatário novo/desconhecido (simulado)
        recipient_score = await self._score_recipient(sender_user_id, receiver_pix_key)
        scores.append(('recipient', recipient_score, 0.25))

        # Calcular score ponderado
        total_weight = sum(weight for _, _, weight in scores)
        weighted_score = sum(score * weight for _, score, weight in scores) / total_weight

        logger.debug(f"Scores por fator: {[(name, score) for name, score, _ in scores]}")
        logger.debug(f"Score composto: {weighted_score:.4f}")

        return round(float(weighted_score), 4)

    def _score_amount(self, amount: Decimal) -> float:
        """
        Pontua risco baseado no valor da transação.

        Valores muito altos ou incomuns aumentam o risco.
        """
        amount_float = float(amount)

        if amount_float >= 10000:
            return 0.8
        elif amount_float >= 5000:
            return 0.6
        elif amount_float >= 2000:
            return 0.4
        elif amount_float >= 1000:
            return 0.2
        else:
            return 0.1

    def _score_time(self, timestamp: datetime) -> float:
        """
        Pontua risco baseado no horário da transação.

        Transações entre 22h e 6h têm maior risco (norma BACEN).
        """
        hour = timestamp.hour

        if hour in self.NIGHT_HOURS or hour in self.EARLY_HOURS:
            return 0.7  # Horário de maior risco
        elif hour in range(6, 8) or hour in range(20, 22):
            return 0.3  # Horário intermediário
        else:
            return 0.1  # Horário comercial normal

    async def _score_frequency(self, user_id: str) -> float:
        """
        Pontua risco baseado na frequência de transações recentes.

        Muitas transações em curto período indicam possível fraude.
        Em produção: consultar banco de dados com histórico real.
        """
        # Stub: em produção consultar histórico real do usuário
        # transactions_last_hour = await db.count_recent_transactions(user_id, hours=1)
        transactions_last_hour = 0  # Simulado

        if transactions_last_hour >= self.MAX_TRANSACTIONS_PER_HOUR:
            return 0.9
        elif transactions_last_hour >= 3:
            return 0.5
        else:
            return 0.1

    async def _score_recipient(self, sender_user_id: str, receiver_pix_key: str) -> float:
        """
        Pontua risco baseado no histórico com o destinatário.

        Destinatários novos (nunca receberam antes) têm maior risco.
        Em produção: consultar histórico de transações.
        """
        # Stub: em produção verificar se já houve transações anteriores
        # is_known_recipient = await db.has_previous_transactions(sender_user_id, receiver_pix_key)
        is_known_recipient = False  # Simulado como desconhecido

        return 0.1 if is_known_recipient else 0.3
