/**
 * Tela de confirmação de transferência Pix.
 *
 * Histórias relacionadas:
 * - US05: Confirmação de dados do destinatário
 *   - CA1: Nome em negrito 20pt, CPF mascarado, botão "Confirmar"
 *   - CA2: Botão "Sim, os dados estão corretos" e "Cancelar"
 * - US07: Teclado numérico para valores (acessível)
 * - US14: Alerta de risco antifraude (fundo amarelo, temporizador 5s)
 */

import React, { useState, useEffect, useCallback } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  ScrollView,
  Alert,
  Vibration,
  AccessibilityInfo,
} from 'react-native';
import { StackNavigationProp } from '@react-navigation/stack';
import { RouteProp } from '@react-navigation/native';

// Tipos
interface RecipientInfo {
  fullName: string;
  cpfMasked: string;
  bankName: string;
  pixKey: string;
  pixKeyType: string;
}

interface TransferResponse {
  transactionId: string;
  status: string;
  recipientInfo: RecipientInfo;
  amount: number;
  fraudScore: number;
  riskAlert: boolean;
  riskCritical: boolean;
  message: string;
}

interface Props {
  navigation: StackNavigationProp<any>;
  route: RouteProp<any>;
}

const PixConfirmScreen: React.FC<Props> = ({ navigation, route }) => {
  const { transferData } = route.params as { transferData: TransferResponse };

  const [confirmTimer, setConfirmTimer] = useState<number | null>(null);
  const [canConfirm, setCanConfirm] = useState(!transferData.riskAlert);
  const [timerCount, setTimerCount] = useState(5);
  const [confirming, setConfirming] = useState(false);

  /**
   * US14 CA1: Temporizador de 5 segundos para alertas de risco.
   * Usuário deve aguardar antes de confirmar.
   */
  useEffect(() => {
    if (transferData.riskAlert && !transferData.riskCritical) {
      // Vibração háptica para alertar (acessibilidade)
      Vibration.vibrate([0, 200, 100, 200]);

      // Anunciar alerta para leitores de tela
      AccessibilityInfo.announceForAccessibility(
        'Atenção! Esta transação apresenta risco. Aguarde 5 segundos para confirmar.'
      );

      const timer = setInterval(() => {
        setTimerCount(prev => {
          if (prev <= 1) {
            clearInterval(timer);
            setCanConfirm(true);
            AccessibilityInfo.announceForAccessibility(
              'Você já pode confirmar ou cancelar a transferência.'
            );
            return 0;
          }
          return prev - 1;
        });
      }, 1000);

      return () => clearInterval(timer);
    }
  }, [transferData.riskAlert, transferData.riskCritical]);

  /**
   * US05 CA2: Confirmar transferência após revisão dos dados.
   */
  const handleConfirm = useCallback(async () => {
    if (!canConfirm) return;

    setConfirming(true);
    try {
      // Chamar API de confirmação
      // const response = await pixApi.confirmTransfer(transferData.transactionId, transferData.riskAlert);
      navigation.navigate('PixSuccess', {
        transactionId: transferData.transactionId,
        amount: transferData.amount,
        recipientName: transferData.recipientInfo.fullName,
      });
    } catch (error) {
      Alert.alert('Erro', 'Não foi possível processar a transferência. Tente novamente.');
    } finally {
      setConfirming(false);
    }
  }, [canConfirm, transferData, navigation]);

  const handleCancel = useCallback(() => {
    Alert.alert(
      'Cancelar transferência',
      'Deseja cancelar esta transferência?',
      [
        { text: 'Não', style: 'cancel' },
        { text: 'Sim, cancelar', onPress: () => navigation.goBack(), style: 'destructive' },
      ]
    );
  }, [navigation]);

  // US14 RN: Transação bloqueada por risco crítico
  if (transferData.riskCritical) {
    return (
      <View style={styles.container}>
        <View style={styles.criticalRiskContainer}>
          <Text style={styles.criticalRiskIcon} accessibilityRole="image" accessibilityLabel="Bloqueado">
            🚫
          </Text>
          <Text style={styles.criticalRiskTitle}>
            Transferência Bloqueada
          </Text>
          <Text style={styles.criticalRiskMessage}>
            {transferData.message}
          </Text>
          <TouchableOpacity
            style={styles.backButton}
            onPress={() => navigation.navigate('Home')}
            accessibilityRole="button"
            accessibilityLabel="Voltar para o início"
          >
            <Text style={styles.backButtonText}>Voltar ao Início</Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={styles.supportButton}
            onPress={() => navigation.navigate('Support')}
            accessibilityRole="button"
            accessibilityLabel="Falar com o suporte"
          >
            <Text style={styles.supportButtonText}>Falar com o Suporte</Text>
          </TouchableOpacity>
        </View>
      </View>
    );
  }

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.contentContainer}
      accessibilityLabel="Tela de confirmação de transferência Pix"
    >
      {/* US14 CA1: Alerta de risco — fundo amarelo */}
      {transferData.riskAlert && (
        <View
          style={styles.riskAlertContainer}
          accessibilityRole="alert"
          accessibilityLabel={`Alerta de risco: ${transferData.message}`}
        >
          <Text style={styles.riskAlertIcon}>⚠️</Text>
          <Text style={styles.riskAlertTitle}>Atenção!</Text>
          <Text style={styles.riskAlertMessage}>{transferData.message}</Text>
          {!canConfirm && (
            <Text style={styles.riskAlertTimer}>
              Aguarde {timerCount} segundo{timerCount !== 1 ? 's' : ''} para continuar
            </Text>
          )}
        </View>
      )}

      {/* US05 CA1: Dados do destinatário em destaque */}
      <View style={styles.recipientCard}>
        <Text style={styles.sectionTitle}>Você está enviando para:</Text>

        {/* Nome em negrito, fonte 20pt (US05 CA1) */}
        <Text
          style={styles.recipientName}
          accessibilityRole="text"
          accessibilityLabel={`Destinatário: ${transferData.recipientInfo.fullName}`}
        >
          {transferData.recipientInfo.fullName}
        </Text>

        {/* CPF mascarado (LGPD - US05 CA1) */}
        <Text style={styles.recipientCpf}>
          CPF: {transferData.recipientInfo.cpfMasked}
        </Text>

        <Text style={styles.recipientBank}>
          Banco: {transferData.recipientInfo.bankName}
        </Text>

        <Text style={styles.recipientKey}>
          Chave Pix: {transferData.recipientInfo.pixKey}
        </Text>
      </View>

      {/* Valor da transferência */}
      <View style={styles.amountCard}>
        <Text style={styles.amountLabel}>Valor</Text>
        <Text
          style={styles.amountValue}
          accessibilityRole="text"
          accessibilityLabel={`Valor: R$ ${transferData.amount.toFixed(2).replace('.', ',')}`}
        >
          R$ {transferData.amount.toFixed(2).replace('.', ',')}
        </Text>
      </View>

      {/* US05 CA2: Botões de confirmação */}
      <View style={styles.buttonsContainer}>
        {/* Botão principal de confirmação */}
        <TouchableOpacity
          style={[
            styles.confirmButton,
            (!canConfirm || confirming) && styles.confirmButtonDisabled,
          ]}
          onPress={handleConfirm}
          disabled={!canConfirm || confirming}
          accessibilityRole="button"
          accessibilityLabel={
            canConfirm
              ? 'Sim, os dados estão corretos. Confirmar transferência'
              : `Aguarde ${timerCount} segundos para confirmar`
          }
          accessibilityState={{ disabled: !canConfirm || confirming }}
        >
          <Text style={styles.confirmButtonText}>
            {confirming
              ? 'Processando...'
              : canConfirm
              ? 'Sim, os dados estão corretos'
              : `Aguarde ${timerCount}s...`}
          </Text>
        </TouchableOpacity>

        {/* Botão cancelar */}
        <TouchableOpacity
          style={styles.cancelButton}
          onPress={handleCancel}
          accessibilityRole="button"
          accessibilityLabel="Cancelar transferência"
        >
          <Text style={styles.cancelButtonText}>Cancelar</Text>
        </TouchableOpacity>
      </View>
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: '#F5F5F5',
  },
  contentContainer: {
    padding: 20,
    paddingBottom: 40,
  },

  // US14 CA1: Alerta de risco — fundo amarelo, texto mínimo 20pt
  riskAlertContainer: {
    backgroundColor: '#FFF3CD',
    borderWidth: 2,
    borderColor: '#FFC107',
    borderRadius: 12,
    padding: 20,
    marginBottom: 20,
    alignItems: 'center',
  },
  riskAlertIcon: {
    fontSize: 40,
    marginBottom: 8,
  },
  riskAlertTitle: {
    fontSize: 22,
    fontWeight: 'bold',
    color: '#856404',
    marginBottom: 8,
    textAlign: 'center',
  },
  riskAlertMessage: {
    fontSize: 18,
    color: '#533F03',
    textAlign: 'center',
    lineHeight: 26,
    marginBottom: 12,
  },
  riskAlertTimer: {
    fontSize: 16,
    color: '#856404',
    fontWeight: '600',
    textAlign: 'center',
  },

  // Risco crítico
  criticalRiskContainer: {
    flex: 1,
    backgroundColor: '#FFF',
    padding: 30,
    alignItems: 'center',
    justifyContent: 'center',
  },
  criticalRiskIcon: {
    fontSize: 60,
    marginBottom: 16,
  },
  criticalRiskTitle: {
    fontSize: 26,
    fontWeight: 'bold',
    color: '#D32F2F',
    marginBottom: 16,
    textAlign: 'center',
  },
  criticalRiskMessage: {
    fontSize: 18,
    color: '#333',
    textAlign: 'center',
    lineHeight: 28,
    marginBottom: 32,
  },

  // US05 CA1: Dados do destinatário
  recipientCard: {
    backgroundColor: '#FFFFFF',
    borderRadius: 12,
    padding: 20,
    marginBottom: 16,
    elevation: 2,
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.1,
    shadowRadius: 4,
  },
  sectionTitle: {
    fontSize: 16,
    color: '#666',
    marginBottom: 12,
  },
  // Nome em negrito, mínimo 20pt (US05 CA1)
  recipientName: {
    fontSize: 22,
    fontWeight: 'bold',
    color: '#1A1A1A',
    marginBottom: 8,
  },
  recipientCpf: {
    fontSize: 18,
    color: '#444',
    marginBottom: 6,
  },
  recipientBank: {
    fontSize: 18,
    color: '#444',
    marginBottom: 6,
  },
  recipientKey: {
    fontSize: 16,
    color: '#666',
  },

  // Valor
  amountCard: {
    backgroundColor: '#FFFFFF',
    borderRadius: 12,
    padding: 20,
    marginBottom: 24,
    alignItems: 'center',
    elevation: 2,
  },
  amountLabel: {
    fontSize: 16,
    color: '#666',
    marginBottom: 8,
  },
  amountValue: {
    fontSize: 32,
    fontWeight: 'bold',
    color: '#1565C0',
  },

  // Botões
  buttonsContainer: {
    gap: 12,
  },
  confirmButton: {
    backgroundColor: '#1565C0',
    borderRadius: 12,
    paddingVertical: 18,
    alignItems: 'center',
    elevation: 2,
  },
  confirmButtonDisabled: {
    backgroundColor: '#9E9E9E',
  },
  confirmButtonText: {
    fontSize: 20,
    fontWeight: 'bold',
    color: '#FFFFFF',
  },
  cancelButton: {
    backgroundColor: '#FFFFFF',
    borderRadius: 12,
    paddingVertical: 18,
    alignItems: 'center',
    borderWidth: 2,
    borderColor: '#D32F2F',
  },
  cancelButtonText: {
    fontSize: 20,
    fontWeight: '600',
    color: '#D32F2F',
  },
  backButton: {
    backgroundColor: '#1565C0',
    borderRadius: 12,
    paddingVertical: 18,
    paddingHorizontal: 40,
    alignItems: 'center',
    marginBottom: 12,
  },
  backButtonText: {
    fontSize: 20,
    fontWeight: 'bold',
    color: '#FFFFFF',
  },
  supportButton: {
    backgroundColor: '#FFFFFF',
    borderRadius: 12,
    paddingVertical: 18,
    paddingHorizontal: 40,
    alignItems: 'center',
    borderWidth: 2,
    borderColor: '#1565C0',
  },
  supportButtonText: {
    fontSize: 20,
    fontWeight: '600',
    color: '#1565C0',
  },
});

export default PixConfirmScreen;
