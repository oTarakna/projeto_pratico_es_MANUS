"""
SeuPix - Motor Antifraude
Microsserviço Python para detecção de fraudes em transações Pix.

Histórias relacionadas:
- US14: Alerta de risco antifraude
  - Consulta ao motor de antifraude e API do BACEN em tempo real
  - Alerta acionado se chave Pix com score de risco elevado
  - Bloqueio definitivo se risco "Crítico"
"""

from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from datetime import datetime
from typing import Optional
import uvicorn
import logging

from app.services.risk_scorer import RiskScorer
from app.services.bacen_integration import BacenIntegration
from app.models.risk_models import RiskRequest, RiskResponse, ReportRequest

# Configuração de logging
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

app = FastAPI(
    title="SeuPix Antifraude API",
    description="Motor de análise de risco para transações Pix do SeuPix",
    version="1.0.0",
    docs_url="/docs",
    redoc_url="/redoc"
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

risk_scorer = RiskScorer()
bacen_integration = BacenIntegration()


@app.get("/health")
async def health_check():
    """Health check endpoint."""
    return {"status": "healthy", "service": "antifraude", "timestamp": datetime.now().isoformat()}


@app.post("/api/v1/risk/score", response_model=RiskResponse)
async def calculate_risk_score(request: RiskRequest):
    """
    Calcula score de risco para uma transação Pix (US14).

    Score:
    - 0.0 a 0.49: Baixo risco (transação normal)
    - 0.50 a 0.89: Risco elevado (exibe alerta amarelo - US14 CA1)
    - 0.90 a 1.0: Risco crítico (bloqueia definitivamente - US14 RN)

    Fatores analisados:
    - Histórico de transações do usuário
    - Score da chave Pix no BACEN
    - Valor da transação vs. padrão do usuário
    - Horário da transação
    - Frequência de transações recentes
    """
    logger.info(f"Calculando score de risco: sender={request.sender_user_id}, "
                f"amount={request.amount}")

    try:
        # Calcular score composto
        risk_score = await risk_scorer.calculate_composite_score(
            sender_user_id=request.sender_user_id,
            receiver_pix_key=request.receiver_pix_key,
            amount=request.amount,
            timestamp=request.timestamp or datetime.now()
        )

        # Consultar BACEN para score da chave Pix
        bacen_score = await bacen_integration.get_pix_key_risk_score(request.receiver_pix_key)

        # Score final: média ponderada
        final_score = round((risk_score * 0.6 + bacen_score * 0.4), 4)

        risk_level = _classify_risk(final_score)

        logger.info(f"Score calculado: {final_score} ({risk_level})")

        return RiskResponse(
            risk_score=final_score,
            risk_level=risk_level,
            internal_score=risk_score,
            bacen_score=bacen_score,
            should_alert=final_score >= 0.5,
            should_block=final_score >= 0.9,
            alert_message=_get_alert_message(risk_level),
            analyzed_at=datetime.now()
        )

    except Exception as e:
        logger.error(f"Erro ao calcular score de risco: {e}")
        # Retornar score baixo em caso de erro (fail-open para não bloquear transações legítimas)
        return RiskResponse(
            risk_score=0.1,
            risk_level="LOW",
            should_alert=False,
            should_block=False,
            alert_message=None,
            analyzed_at=datetime.now()
        )


@app.post("/api/v1/reports")
async def report_suspicious_transaction(request: ReportRequest):
    """
    Registra transação suspeita reportada pelo tutor (US26).
    Alimenta o modelo de aprendizado do motor antifraude.
    """
    logger.info(f"Transação reportada: transaction_id={request.transaction_id}, "
                f"by_tutor={request.reported_by_tutor}")

    # Em produção: salvar no banco e retreinar modelo periodicamente
    return {
        "message": "Transação reportada com sucesso. Obrigado por ajudar a manter o SeuPix seguro.",
        "transaction_id": request.transaction_id,
        "reported_at": datetime.now().isoformat()
    }


@app.get("/api/v1/risk/history/{user_id}")
async def get_risk_history(user_id: str, limit: int = 10):
    """
    Retorna histórico de scores de risco do usuário.
    Usado para análise comportamental.
    """
    # Em produção: consultar banco de dados
    return {
        "user_id": user_id,
        "history": [],
        "message": "Histórico de risco do usuário"
    }


def _classify_risk(score: float) -> str:
    """Classifica nível de risco baseado no score."""
    if score >= 0.9:
        return "CRITICAL"
    elif score >= 0.5:
        return "HIGH"
    elif score >= 0.3:
        return "MEDIUM"
    else:
        return "LOW"


def _get_alert_message(risk_level: str) -> Optional[str]:
    """
    Retorna mensagem de alerta em linguagem acessível (US14 RN - sem termos técnicos).
    """
    messages = {
        "CRITICAL": (
            "Esta transferência foi bloqueada porque identificamos características "
            "muito suspeitas. Se você não reconhece este destinatário, pode ser uma tentativa de golpe. "
            "Entre em contato com nosso suporte."
        ),
        "HIGH": (
            "Atenção! Identificamos algo incomum nesta transferência. "
            "Verifique com cuidado se você conhece o destinatário antes de confirmar. "
            "Em caso de dúvida, cancele e fale com alguém de confiança."
        ),
        "MEDIUM": None,
        "LOW": None
    }
    return messages.get(risk_level)


if __name__ == "__main__":
    uvicorn.run(app, host="0.0.0.0", port=8090)
