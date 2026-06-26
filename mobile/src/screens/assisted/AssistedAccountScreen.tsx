/**
 * Tela de Conta Assistida — Gerenciamento pelo Idoso.
 *
 * Histórias relacionadas:
 * - US28: Ativação do modo assistido
 * - US29: Adição de responsável (link, código, QR Code)
 * - US30: Remoção de responsável
 * - US31: Configuração de níveis de acesso
 */

import React, { useState, useCallback } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  ScrollView,
  Alert,
  Switch,
  AccessibilityInfo,
} from 'react-native';
import QRCode from 'react-native-qrcode-svg';

interface AccessLevel {
  id: string;
  label: string;
  description: string;
  icon: string;
}

const ACCESS_LEVELS: AccessLevel[] = [
  {
    id: 'BASIC',
    label: 'Básico',
    description: 'Apenas visualizar saldo e extrato',
    icon: '👁️',
  },
  {
    id: 'SUPERVISED',
    label: 'Supervisionado',
    description: 'Visualizar e receber alertas de transações',
    icon: '🔔',
  },
  {
    id: 'DEPENDENT',
    label: 'Dependente',
    description: 'Acesso completo de visualização e alertas',
    icon: '🤝',
  },
  {
    id: 'CUSTOM',
    label: 'Personalizado',
    description: 'Configurar permissões individualmente',
    icon: '⚙️',
  },
];

interface Props {
  navigation: any;
}

const AssistedAccountScreen: React.FC<Props> = ({ navigation }) => {
  const [assistedModeActive, setAssistedModeActive] = useState(false);
  const [lgpdConsent, setLgpdConsent] = useState(false);
  const [hasResponsible, setHasResponsible] = useState(false);
  const [responsibleName, setResponsibleName] = useState('');
  const [selectedAccessLevel, setSelectedAccessLevel] = useState('BASIC');
  const [showAddResponsible, setShowAddResponsible] = useState(false);
  const [generatedCode, setGeneratedCode] = useState('');
  const [codeType, setCodeType] = useState<'CODE' | 'QR_CODE' | 'LINK'>('CODE');

  /**
   * US28: Ativar modo assistido com consentimento LGPD.
   */
  const handleActivateAssistedMode = useCallback((value: boolean) => {
    if (value && !lgpdConsent) {
      Alert.alert(
        'Consentimento Necessário',
        'Para ativar o modo assistido, você precisa autorizar o compartilhamento de dados com seu responsável. ' +
        'Isso inclui saldo, extrato e transações.\n\n' +
        'O responsável NÃO poderá fazer transferências ou alterar seus dados.',
        [
          { text: 'Não autorizo', style: 'cancel' },
          {
            text: 'Autorizo',
            onPress: () => {
              setLgpdConsent(true);
              setAssistedModeActive(true);
              AccessibilityInfo.announceForAccessibility('Modo assistido ativado com sucesso');
            },
          },
        ]
      );
    } else if (!value) {
      Alert.alert(
        'Desativar Modo Assistido',
        'Ao desativar, seu responsável perderá o acesso à sua conta. Deseja continuar?',
        [
          { text: 'Cancelar', style: 'cancel' },
          {
            text: 'Desativar',
            style: 'destructive',
            onPress: () => {
              setAssistedModeActive(false);
              setHasResponsible(false);
              setResponsibleName('');
            },
          },
        ]
      );
    } else {
      setAssistedModeActive(value);
    }
  }, [lgpdConsent]);

  /**
   * US29: Gerar código para adicionar responsável.
   */
  const handleGenerateCode = useCallback((type: 'CODE' | 'QR_CODE' | 'LINK') => {
    setCodeType(type);
    // Em produção: chamar API para gerar código
    const code = type === 'CODE'
      ? Math.random().toString(36).substring(2, 8).toUpperCase()
      : `https://app.seupix.com.br/link/${Math.random().toString(36).substring(2, 34)}`;
    setGeneratedCode(code);
    AccessibilityInfo.announceForAccessibility(
      `Código gerado. Compartilhe com seu responsável. Válido por 15 minutos.`
    );
  }, []);

  /**
   * US30: Remover responsável.
   */
  const handleRemoveResponsible = useCallback(() => {
    Alert.alert(
      'Remover Responsável',
      `Deseja remover ${responsibleName} como seu responsável?\n\n` +
      'O acesso será revogado imediatamente.',
      [
        { text: 'Cancelar', style: 'cancel' },
        {
          text: 'Remover',
          style: 'destructive',
          onPress: () => {
            setHasResponsible(false);
            setResponsibleName('');
            AccessibilityInfo.announceForAccessibility('Responsável removido com sucesso');
            Alert.alert('Pronto!', 'Responsável removido. O acesso foi revogado imediatamente.');
          },
        },
      ]
    );
  }, [responsibleName]);

  /**
   * US31: Configurar nível de acesso.
   */
  const handleSelectAccessLevel = useCallback((levelId: string) => {
    const level = ACCESS_LEVELS.find(l => l.id === levelId);
    if (!level) return;

    if (levelId === 'CUSTOM') {
      navigation.navigate('CustomPermissions');
      return;
    }

    Alert.alert(
      `Nível de Acesso: ${level.label}`,
      `${level.description}\n\nDeseja aplicar este nível de acesso?`,
      [
        { text: 'Cancelar', style: 'cancel' },
        {
          text: 'Aplicar',
          onPress: () => {
            setSelectedAccessLevel(levelId);
            AccessibilityInfo.announceForAccessibility(
              `Nível de acesso alterado para ${level.label}`
            );
          },
        },
      ]
    );
  }, [navigation]);

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Text style={styles.pageTitle}>Conta Assistida</Text>
      <Text style={styles.pageSubtitle}>
        Permita que um familiar de confiança acompanhe sua conta
      </Text>

      {/* ============================================================ */}
      {/* US28: Ativação do Modo Assistido */}
      {/* ============================================================ */}
      <View style={styles.card}>
        <View style={styles.cardHeader}>
          <Text style={styles.cardTitle}>Modo Assistido</Text>
          <Switch
            value={assistedModeActive}
            onValueChange={handleActivateAssistedMode}
            trackColor={{ false: '#E0E0E0', true: '#1565C0' }}
            thumbColor={assistedModeActive ? '#FFF' : '#9E9E9E'}
            accessibilityRole="switch"
            accessibilityLabel="Ativar ou desativar modo assistido"
            accessibilityState={{ checked: assistedModeActive }}
          />
        </View>
        <Text style={styles.cardDescription}>
          {assistedModeActive
            ? '✅ Ativo — Seu responsável pode acompanhar sua conta'
            : 'Desativado — Ative para adicionar um responsável'}
        </Text>
      </View>

      {/* ============================================================ */}
      {/* US29: Adicionar Responsável */}
      {/* ============================================================ */}
      {assistedModeActive && !hasResponsible && (
        <View style={styles.card}>
          <Text style={styles.cardTitle}>Adicionar Responsável</Text>
          <Text style={styles.cardDescription}>
            Escolha como compartilhar o código com seu familiar:
          </Text>

          <View style={styles.codeTypeButtons}>
            {[
              { type: 'CODE' as const, label: '🔢 Código', desc: '6 dígitos' },
              { type: 'QR_CODE' as const, label: '📱 QR Code', desc: 'Escanear' },
              { type: 'LINK' as const, label: '🔗 Link', desc: 'Enviar link' },
            ].map(({ type, label, desc }) => (
              <TouchableOpacity
                key={type}
                style={[styles.codeTypeButton, codeType === type && styles.codeTypeButtonActive]}
                onPress={() => handleGenerateCode(type)}
                accessibilityRole="button"
                accessibilityLabel={`Gerar ${label}`}
              >
                <Text style={styles.codeTypeIcon}>{label.split(' ')[0]}</Text>
                <Text style={[styles.codeTypeLabel, codeType === type && styles.codeTypeLabelActive]}>
                  {label.split(' ')[1]}
                </Text>
                <Text style={styles.codeTypeDesc}>{desc}</Text>
              </TouchableOpacity>
            ))}
          </View>

          {generatedCode !== '' && (
            <View style={styles.generatedCodeContainer}>
              {codeType === 'QR_CODE' ? (
                <View style={styles.qrCodeWrapper}>
                  <QRCode value={generatedCode} size={200} />
                </View>
              ) : (
                <Text
                  style={styles.generatedCode}
                  accessibilityRole="text"
                  accessibilityLabel={`Código gerado: ${generatedCode}`}
                >
                  {generatedCode}
                </Text>
              )}
              <Text style={styles.codeExpiry}>⏱️ Válido por 15 minutos</Text>
            </View>
          )}
        </View>
      )}

      {/* Responsável vinculado */}
      {hasResponsible && (
        <>
          <View style={styles.card}>
            <Text style={styles.cardTitle}>Seu Responsável</Text>
            <View style={styles.responsibleInfo}>
              <Text style={styles.responsibleAvatar}>👤</Text>
              <View>
                <Text style={styles.responsibleName}>{responsibleName || 'Maria Silva'}</Text>
                <Text style={styles.responsibleStatus}>✅ Vinculado</Text>
              </View>
            </View>

            {/* US30: Remover responsável */}
            <TouchableOpacity
              style={styles.removeButton}
              onPress={handleRemoveResponsible}
              accessibilityRole="button"
              accessibilityLabel="Remover responsável"
            >
              <Text style={styles.removeButtonText}>Remover Responsável</Text>
            </TouchableOpacity>
          </View>

          {/* ============================================================ */}
          {/* US31: Nível de Acesso */}
          {/* ============================================================ */}
          <View style={styles.card}>
            <Text style={styles.cardTitle}>Nível de Acesso</Text>
            <Text style={styles.cardDescription}>
              Escolha o que seu responsável pode ver:
            </Text>

            {ACCESS_LEVELS.map((level) => (
              <TouchableOpacity
                key={level.id}
                style={[
                  styles.accessLevelItem,
                  selectedAccessLevel === level.id && styles.accessLevelItemActive,
                ]}
                onPress={() => handleSelectAccessLevel(level.id)}
                accessibilityRole="radio"
                accessibilityLabel={`${level.label}: ${level.description}`}
                accessibilityState={{ checked: selectedAccessLevel === level.id }}
              >
                <Text style={styles.accessLevelIcon}>{level.icon}</Text>
                <View style={styles.accessLevelText}>
                  <Text style={[
                    styles.accessLevelLabel,
                    selectedAccessLevel === level.id && styles.accessLevelLabelActive,
                  ]}>
                    {level.label}
                  </Text>
                  <Text style={styles.accessLevelDesc}>{level.description}</Text>
                </View>
                {selectedAccessLevel === level.id && (
                  <Text style={styles.checkmark}>✓</Text>
                )}
              </TouchableOpacity>
            ))}
          </View>
        </>
      )}

      {/* Aviso de segurança */}
      <View style={styles.securityNote}>
        <Text style={styles.securityNoteText}>
          🔒 Seu responsável NUNCA poderá fazer transferências, alterar sua senha ou encerrar sua conta.
        </Text>
      </View>
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#F5F5F5' },
  content: { padding: 20, paddingBottom: 40 },

  pageTitle: { fontSize: 26, fontWeight: 'bold', color: '#1A1A1A', marginBottom: 8 },
  pageSubtitle: { fontSize: 16, color: '#666', marginBottom: 24, lineHeight: 24 },

  card: {
    backgroundColor: '#FFF',
    borderRadius: 16,
    padding: 20,
    marginBottom: 16,
    elevation: 2,
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.1,
    shadowRadius: 4,
  },
  cardHeader: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 },
  cardTitle: { fontSize: 20, fontWeight: 'bold', color: '#1A1A1A', marginBottom: 8 },
  cardDescription: { fontSize: 16, color: '#555', lineHeight: 24 },

  codeTypeButtons: { flexDirection: 'row', gap: 8, marginTop: 16 },
  codeTypeButton: {
    flex: 1,
    backgroundColor: '#F5F5F5',
    borderRadius: 12,
    padding: 12,
    alignItems: 'center',
    borderWidth: 2,
    borderColor: 'transparent',
  },
  codeTypeButtonActive: { borderColor: '#1565C0', backgroundColor: '#E3F2FD' },
  codeTypeIcon: { fontSize: 24, marginBottom: 4 },
  codeTypeLabel: { fontSize: 14, fontWeight: '600', color: '#333' },
  codeTypeLabelActive: { color: '#1565C0' },
  codeTypeDesc: { fontSize: 12, color: '#666' },

  generatedCodeContainer: { alignItems: 'center', marginTop: 20, gap: 12 },
  qrCodeWrapper: { padding: 16, backgroundColor: '#FFF', borderRadius: 12 },
  generatedCode: {
    fontSize: 36,
    fontWeight: 'bold',
    color: '#1565C0',
    letterSpacing: 8,
    textAlign: 'center',
  },
  codeExpiry: { fontSize: 16, color: '#F57C00', fontWeight: '600' },

  responsibleInfo: { flexDirection: 'row', alignItems: 'center', gap: 16, marginBottom: 16 },
  responsibleAvatar: { fontSize: 48 },
  responsibleName: { fontSize: 20, fontWeight: 'bold', color: '#1A1A1A' },
  responsibleStatus: { fontSize: 16, color: '#2E7D32' },

  removeButton: {
    borderWidth: 2,
    borderColor: '#D32F2F',
    borderRadius: 12,
    paddingVertical: 14,
    alignItems: 'center',
  },
  removeButtonText: { fontSize: 18, fontWeight: '600', color: '#D32F2F' },

  accessLevelItem: {
    flexDirection: 'row',
    alignItems: 'center',
    padding: 16,
    borderRadius: 12,
    borderWidth: 2,
    borderColor: '#E0E0E0',
    marginBottom: 8,
    gap: 12,
  },
  accessLevelItemActive: { borderColor: '#1565C0', backgroundColor: '#E3F2FD' },
  accessLevelIcon: { fontSize: 28 },
  accessLevelText: { flex: 1 },
  accessLevelLabel: { fontSize: 18, fontWeight: '600', color: '#333' },
  accessLevelLabelActive: { color: '#1565C0' },
  accessLevelDesc: { fontSize: 14, color: '#666', marginTop: 2 },
  checkmark: { fontSize: 22, color: '#1565C0', fontWeight: 'bold' },

  securityNote: {
    backgroundColor: '#E8F5E9',
    borderRadius: 12,
    padding: 16,
    borderLeftWidth: 4,
    borderLeftColor: '#2E7D32',
  },
  securityNoteText: { fontSize: 16, color: '#1B5E20', lineHeight: 24 },
});

export default AssistedAccountScreen;
