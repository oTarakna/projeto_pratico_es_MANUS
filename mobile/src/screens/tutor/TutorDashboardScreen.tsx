/**
 * Dashboard do Tutor/Responsável.
 *
 * Histórias relacionadas:
 * - US19: Acesso à conta do idoso (somente leitura)
 * - US20: Configuração de notificações por valor mínimo
 * - US21: Modo conta assistida (sessão com timer)
 * - US24: Filtro de extrato por período
 * - US25: Dashboard de gastos e alertas
 * - US26: Envio de aviso de transação suspeita
 * - US27: Histórico de ações do responsável
 */

import React, { useState, useCallback, useEffect } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  ScrollView,
  Alert,
  TextInput,
  AccessibilityInfo,
} from 'react-native';

interface Props {
  navigation: any;
}

const TutorDashboardScreen: React.FC<Props> = ({ navigation }) => {
  const [sessionActive, setSessionActive] = useState(false);
  const [sessionTimeLeft, setSessionTimeLeft] = useState(15 * 60); // 15 min em segundos
  const [notificationThreshold, setNotificationThreshold] = useState('100');
  const [alertDescription, setAlertDescription] = useState('');
  const [sendingAlert, setSendingAlert] = useState(false);

  // Dados simulados do idoso vinculado
  const elderlyData = {
    name: 'João da Silva',
    balance: 2450.80,
    lastTransaction: { amount: 150.00, recipient: 'Farmácia Central', date: '25/06/2024' },
    monthlySpent: 1230.50,
    alertCount: 2,
  };

  /**
   * US21 CA2: Timer de sessão — expira em 15 minutos.
   */
  useEffect(() => {
    if (!sessionActive) return;

    const timer = setInterval(() => {
      setSessionTimeLeft(prev => {
        if (prev <= 1) {
          clearInterval(timer);
          setSessionActive(false);
          Alert.alert(
            'Sessão Encerrada',
            'Sua sessão expirou após 15 minutos. Inicie uma nova sessão para continuar.',
            [{ text: 'OK' }]
          );
          return 0;
        }
        return prev - 1;
      });
    }, 1000);

    return () => clearInterval(timer);
  }, [sessionActive]);

  const formatTime = (seconds: number): string => {
    const m = Math.floor(seconds / 60);
    const s = seconds % 60;
    return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
  };

  /**
   * US21: Iniciar sessão de visualização.
   */
  const handleStartSession = useCallback(() => {
    setSessionActive(true);
    setSessionTimeLeft(15 * 60);
    AccessibilityInfo.announceForAccessibility(
      'Sessão iniciada. Você tem 15 minutos para visualizar a conta.'
    );
  }, []);

  /**
   * US20: Salvar configuração de notificações.
   */
  const handleSaveNotificationThreshold = useCallback(() => {
    const value = parseFloat(notificationThreshold.replace(',', '.'));
    if (isNaN(value) || value < 0) {
      Alert.alert('Valor inválido', 'Digite um valor válido. Use 0 para desativar as notificações.');
      return;
    }
    // Em produção: chamar API
    const message = value === 0
      ? 'Notificações desativadas'
      : `Você será notificado para transações acima de R$ ${value.toFixed(2).replace('.', ',')}`;
    Alert.alert('Configuração salva', message);
  }, [notificationThreshold]);

  /**
   * US26: Enviar aviso de transação suspeita.
   */
  const handleSendAlert = useCallback(async () => {
    if (!alertDescription.trim()) {
      Alert.alert('Campo obrigatório', 'Descreva o motivo do aviso antes de enviar.');
      return;
    }

    setSendingAlert(true);
    try {
      // Em produção: chamar API
      setAlertDescription('');
      Alert.alert(
        'Aviso Enviado!',
        `${elderlyData.name} foi notificado sobre a transação suspeita.`
      );
      AccessibilityInfo.announceForAccessibility('Aviso enviado com sucesso');
    } catch (error) {
      Alert.alert('Erro', 'Não foi possível enviar o aviso. Tente novamente.');
    } finally {
      setSendingAlert(false);
    }
  }, [alertDescription, elderlyData.name]);

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Text style={styles.pageTitle}>Painel do Responsável</Text>
      <Text style={styles.elderlyName}>Acompanhando: {elderlyData.name}</Text>

      {/* ============================================================ */}
      {/* US21: Sessão de Visualização */}
      {/* ============================================================ */}
      {!sessionActive ? (
        <TouchableOpacity
          style={styles.startSessionButton}
          onPress={handleStartSession}
          accessibilityRole="button"
          accessibilityLabel="Iniciar sessão de visualização da conta"
        >
          <Text style={styles.startSessionText}>👁️ Iniciar Visualização da Conta</Text>
          <Text style={styles.startSessionSubtext}>Sessão de 15 minutos</Text>
        </TouchableOpacity>
      ) : (
        <View style={styles.sessionActiveCard}>
          <Text style={styles.sessionActiveTitle}>✅ Sessão Ativa</Text>
          <Text style={styles.sessionTimer}>
            Tempo restante: {formatTime(sessionTimeLeft)}
          </Text>
          <Text style={styles.sessionNote}>
            Apenas visualização — você não pode fazer transferências
          </Text>
        </View>
      )}

      {/* ============================================================ */}
      {/* US25: Dashboard de Gastos */}
      {/* ============================================================ */}
      {sessionActive && (
        <>
          <View style={styles.dashboardGrid}>
            <View style={styles.dashboardCard}>
              <Text style={styles.dashboardLabel}>Saldo</Text>
              <Text style={styles.dashboardValue}>
                R$ {elderlyData.balance.toFixed(2).replace('.', ',')}
              </Text>
            </View>
            <View style={styles.dashboardCard}>
              <Text style={styles.dashboardLabel}>Gasto no Mês</Text>
              <Text style={[styles.dashboardValue, styles.spentValue]}>
                R$ {elderlyData.monthlySpent.toFixed(2).replace('.', ',')}
              </Text>
            </View>
          </View>

          {/* Última transação */}
          <View style={styles.card}>
            <Text style={styles.cardTitle}>Última Transação</Text>
            <View style={styles.transactionRow}>
              <View>
                <Text style={styles.transactionRecipient}>
                  {elderlyData.lastTransaction.recipient}
                </Text>
                <Text style={styles.transactionDate}>
                  {elderlyData.lastTransaction.date}
                </Text>
              </View>
              <Text style={styles.transactionAmount}>
                R$ {elderlyData.lastTransaction.amount.toFixed(2).replace('.', ',')}
              </Text>
            </View>
          </View>

          {/* US24: Ver extrato completo */}
          <TouchableOpacity
            style={styles.viewStatementButton}
            onPress={() => navigation.navigate('TutorStatement')}
            accessibilityRole="button"
            accessibilityLabel="Ver extrato completo com filtros"
          >
            <Text style={styles.viewStatementText}>📋 Ver Extrato Completo</Text>
          </TouchableOpacity>
        </>
      )}

      {/* ============================================================ */}
      {/* US20: Configuração de Notificações */}
      {/* ============================================================ */}
      <View style={styles.card}>
        <Text style={styles.cardTitle}>🔔 Notificações</Text>
        <Text style={styles.cardDescription}>
          Receba alertas para transações acima de:
        </Text>
        <View style={styles.thresholdRow}>
          <Text style={styles.currencySymbol}>R$</Text>
          <TextInput
            style={styles.thresholdInput}
            value={notificationThreshold}
            onChangeText={setNotificationThreshold}
            keyboardType="decimal-pad"
            placeholder="0,00"
            accessibilityLabel="Valor mínimo para notificações. Digite 0 para desativar"
          />
          <TouchableOpacity
            style={styles.saveButton}
            onPress={handleSaveNotificationThreshold}
            accessibilityRole="button"
            accessibilityLabel="Salvar configuração de notificações"
          >
            <Text style={styles.saveButtonText}>Salvar</Text>
          </TouchableOpacity>
        </View>
        <Text style={styles.thresholdHint}>
          Digite R$ 0,00 para desativar as notificações
        </Text>
      </View>

      {/* ============================================================ */}
      {/* US26: Enviar Aviso de Transação Suspeita */}
      {/* ============================================================ */}
      <View style={styles.card}>
        <Text style={styles.cardTitle}>⚠️ Enviar Aviso</Text>
        <Text style={styles.cardDescription}>
          Identificou algo suspeito? Avise {elderlyData.name}:
        </Text>
        <TextInput
          style={styles.alertInput}
          value={alertDescription}
          onChangeText={setAlertDescription}
          placeholder="Descreva o motivo do aviso..."
          placeholderTextColor="#999"
          multiline
          numberOfLines={3}
          accessibilityLabel="Descreva o motivo do aviso de transação suspeita"
        />
        <TouchableOpacity
          style={[styles.alertButton, sendingAlert && styles.alertButtonDisabled]}
          onPress={handleSendAlert}
          disabled={sendingAlert}
          accessibilityRole="button"
          accessibilityLabel="Enviar aviso de transação suspeita"
        >
          <Text style={styles.alertButtonText}>
            {sendingAlert ? 'Enviando...' : '📢 Enviar Aviso'}
          </Text>
        </TouchableOpacity>
      </View>

      {/* US27: Histórico de ações */}
      <TouchableOpacity
        style={styles.historyButton}
        onPress={() => navigation.navigate('TutorHistory')}
        accessibilityRole="button"
        accessibilityLabel="Ver histórico de ações do responsável"
      >
        <Text style={styles.historyButtonText}>📜 Histórico de Ações</Text>
      </TouchableOpacity>
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#F5F5F5' },
  content: { padding: 20, paddingBottom: 40 },

  pageTitle: { fontSize: 26, fontWeight: 'bold', color: '#1A1A1A', marginBottom: 4 },
  elderlyName: { fontSize: 18, color: '#1565C0', marginBottom: 24, fontWeight: '600' },

  startSessionButton: {
    backgroundColor: '#1565C0',
    borderRadius: 16,
    padding: 24,
    alignItems: 'center',
    marginBottom: 20,
  },
  startSessionText: { fontSize: 20, fontWeight: 'bold', color: '#FFF', marginBottom: 4 },
  startSessionSubtext: { fontSize: 16, color: '#90CAF9' },

  sessionActiveCard: {
    backgroundColor: '#E8F5E9',
    borderRadius: 16,
    padding: 20,
    marginBottom: 20,
    borderLeftWidth: 4,
    borderLeftColor: '#2E7D32',
  },
  sessionActiveTitle: { fontSize: 20, fontWeight: 'bold', color: '#1B5E20', marginBottom: 8 },
  sessionTimer: { fontSize: 28, fontWeight: 'bold', color: '#2E7D32', marginBottom: 8 },
  sessionNote: { fontSize: 14, color: '#388E3C' },

  dashboardGrid: { flexDirection: 'row', gap: 12, marginBottom: 16 },
  dashboardCard: {
    flex: 1,
    backgroundColor: '#FFF',
    borderRadius: 12,
    padding: 16,
    alignItems: 'center',
    elevation: 2,
  },
  dashboardLabel: { fontSize: 14, color: '#666', marginBottom: 8 },
  dashboardValue: { fontSize: 22, fontWeight: 'bold', color: '#1A1A1A' },
  spentValue: { color: '#D32F2F' },

  card: {
    backgroundColor: '#FFF',
    borderRadius: 16,
    padding: 20,
    marginBottom: 16,
    elevation: 2,
  },
  cardTitle: { fontSize: 20, fontWeight: 'bold', color: '#1A1A1A', marginBottom: 8 },
  cardDescription: { fontSize: 16, color: '#555', lineHeight: 24, marginBottom: 12 },

  transactionRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  transactionRecipient: { fontSize: 18, fontWeight: '600', color: '#333' },
  transactionDate: { fontSize: 14, color: '#666', marginTop: 4 },
  transactionAmount: { fontSize: 20, fontWeight: 'bold', color: '#D32F2F' },

  viewStatementButton: {
    backgroundColor: '#E3F2FD',
    borderRadius: 12,
    paddingVertical: 16,
    alignItems: 'center',
    marginBottom: 16,
    borderWidth: 2,
    borderColor: '#1565C0',
  },
  viewStatementText: { fontSize: 18, fontWeight: '600', color: '#1565C0' },

  thresholdRow: { flexDirection: 'row', alignItems: 'center', gap: 8, marginBottom: 8 },
  currencySymbol: { fontSize: 20, fontWeight: 'bold', color: '#333' },
  thresholdInput: {
    flex: 1,
    fontSize: 22,
    fontWeight: 'bold',
    color: '#1A1A1A',
    borderWidth: 2,
    borderColor: '#E0E0E0',
    borderRadius: 8,
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  saveButton: {
    backgroundColor: '#1565C0',
    borderRadius: 8,
    paddingVertical: 12,
    paddingHorizontal: 20,
  },
  saveButtonText: { fontSize: 16, fontWeight: 'bold', color: '#FFF' },
  thresholdHint: { fontSize: 14, color: '#888' },

  alertInput: {
    borderWidth: 2,
    borderColor: '#E0E0E0',
    borderRadius: 12,
    padding: 16,
    fontSize: 16,
    color: '#333',
    marginBottom: 12,
    minHeight: 80,
    textAlignVertical: 'top',
  },
  alertButton: {
    backgroundColor: '#F57C00',
    borderRadius: 12,
    paddingVertical: 16,
    alignItems: 'center',
  },
  alertButtonDisabled: { backgroundColor: '#9E9E9E' },
  alertButtonText: { fontSize: 18, fontWeight: 'bold', color: '#FFF' },

  historyButton: {
    backgroundColor: '#FFF',
    borderRadius: 12,
    paddingVertical: 16,
    alignItems: 'center',
    borderWidth: 2,
    borderColor: '#666',
  },
  historyButtonText: { fontSize: 18, fontWeight: '600', color: '#333' },
});

export default TutorDashboardScreen;
