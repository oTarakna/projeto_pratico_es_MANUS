"""
Testes unitários do motor de scoring de risco.
Cobertura mínima: 80% (requisito do projeto).
"""

import pytest
from decimal import Decimal
from datetime import datetime
from app.services.risk_scorer import RiskScorer


@pytest.fixture
def risk_scorer():
    return RiskScorer()


class TestAmountScoring:
    """Testes de pontuação por valor da transação."""

    def test_low_amount_low_risk(self, risk_scorer):
        """Valores baixos devem ter score baixo."""
        score = risk_scorer._score_amount(Decimal("100.00"))
        assert score <= 0.2

    def test_medium_amount_medium_risk(self, risk_scorer):
        """Valores médios devem ter score médio."""
        score = risk_scorer._score_amount(Decimal("1500.00"))
        assert 0.2 <= score <= 0.5

    def test_high_amount_high_risk(self, risk_scorer):
        """Valores altos devem ter score alto."""
        score = risk_scorer._score_amount(Decimal("6000.00"))
        assert score >= 0.5

    def test_very_high_amount_critical_risk(self, risk_scorer):
        """Valores muito altos devem ter score crítico."""
        score = risk_scorer._score_amount(Decimal("15000.00"))
        assert score >= 0.7


class TestTimeScoring:
    """Testes de pontuação por horário da transação."""

    def test_business_hours_low_risk(self, risk_scorer):
        """Transações em horário comercial devem ter risco baixo."""
        timestamp = datetime(2024, 1, 15, 14, 30)  # 14h30
        score = risk_scorer._score_time(timestamp)
        assert score <= 0.2

    def test_night_hours_high_risk(self, risk_scorer):
        """Transações noturnas (22h-6h) devem ter risco alto."""
        timestamp = datetime(2024, 1, 15, 23, 0)  # 23h
        score = risk_scorer._score_time(timestamp)
        assert score >= 0.5

    def test_early_morning_high_risk(self, risk_scorer):
        """Transações de madrugada devem ter risco alto."""
        timestamp = datetime(2024, 1, 15, 3, 0)  # 3h
        score = risk_scorer._score_time(timestamp)
        assert score >= 0.5


class TestCompositeScore:
    """Testes do score composto."""

    @pytest.mark.asyncio
    async def test_normal_transaction_low_score(self, risk_scorer):
        """Transação normal deve ter score baixo."""
        score = await risk_scorer.calculate_composite_score(
            sender_user_id="user-123",
            receiver_pix_key="user@email.com",
            amount=Decimal("100.00"),
            timestamp=datetime(2024, 1, 15, 14, 0)  # 14h
        )
        assert 0.0 <= score <= 0.5

    @pytest.mark.asyncio
    async def test_suspicious_transaction_high_score(self, risk_scorer):
        """Transação suspeita (alto valor, madrugada) deve ter score alto."""
        score = await risk_scorer.calculate_composite_score(
            sender_user_id="user-123",
            receiver_pix_key="random-key-uuid",
            amount=Decimal("8000.00"),
            timestamp=datetime(2024, 1, 15, 2, 0)  # 2h da manhã
        )
        assert score >= 0.4

    @pytest.mark.asyncio
    async def test_score_range_valid(self, risk_scorer):
        """Score deve sempre estar entre 0.0 e 1.0."""
        score = await risk_scorer.calculate_composite_score(
            sender_user_id="user-123",
            receiver_pix_key="12345678901",
            amount=Decimal("500.00"),
            timestamp=datetime.now()
        )
        assert 0.0 <= score <= 1.0
