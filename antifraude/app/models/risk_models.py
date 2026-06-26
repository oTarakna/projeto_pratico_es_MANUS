"""
Modelos de dados do motor antifraude do SeuPix.
"""

from pydantic import BaseModel, Field
from datetime import datetime
from typing import Optional
from decimal import Decimal


class RiskRequest(BaseModel):
    """Requisição de cálculo de score de risco (US14)."""
    sender_user_id: str = Field(..., description="ID do usuário remetente")
    receiver_pix_key: str = Field(..., description="Chave Pix do destinatário")
    amount: Decimal = Field(..., gt=0, description="Valor da transação")
    timestamp: Optional[datetime] = Field(None, description="Timestamp da transação")

    class Config:
        json_encoders = {Decimal: str}


class RiskResponse(BaseModel):
    """Resposta do cálculo de score de risco."""
    risk_score: float = Field(..., ge=0.0, le=1.0, description="Score final de risco (0.0 a 1.0)")
    risk_level: str = Field(..., description="Nível: LOW, MEDIUM, HIGH, CRITICAL")
    internal_score: Optional[float] = Field(None, description="Score interno do modelo")
    bacen_score: Optional[float] = Field(None, description="Score da chave Pix no BACEN")
    should_alert: bool = Field(..., description="Deve exibir alerta ao usuário (US14 CA1)")
    should_block: bool = Field(..., description="Deve bloquear definitivamente (US14 RN)")
    alert_message: Optional[str] = Field(None, description="Mensagem de alerta em linguagem acessível")
    analyzed_at: datetime = Field(..., description="Timestamp da análise")


class ReportRequest(BaseModel):
    """Requisição de reporte de transação suspeita (US26)."""
    transaction_id: str = Field(..., description="ID da transação")
    reported_by_tutor: bool = Field(False, description="Se foi reportada pelo tutor")
    timestamp: Optional[str] = Field(None, description="Timestamp do reporte")


class TransactionFeatures(BaseModel):
    """Features extraídas de uma transação para o modelo de ML."""
    amount: float
    hour_of_day: int
    day_of_week: int
    is_new_recipient: bool
    user_avg_transaction: float
    amount_deviation: float  # Desvio do valor médio do usuário
    transactions_last_hour: int
    transactions_last_day: int
    recipient_risk_score: float  # Score da chave no BACEN
