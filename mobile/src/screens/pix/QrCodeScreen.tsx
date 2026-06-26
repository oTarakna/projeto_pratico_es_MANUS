/**
 * Tela de QR Code Pix — Leitura e Geração.
 *
 * Histórias relacionadas:
 * - US06: Leitura de QR Code Pix pela câmera
 *   - CA1: Câmera com enquadramento automático
 *   - CA2: Dados preenchidos automaticamente
 *   - CA3: Mensagem de erro para QR Code inválido
 *   - CA4: Confirmação dos dados antes de enviar
 *   - CA5: Pix Copia e Cola
 * - US17: Geração de QR Code para recebimento
 *   - CA1: Chave Pix principal selecionada automaticamente
 *   - CA2: QR Code ampliado no centro da tela
 *   - CA3: Opção de inserir valor
 *   - CA4: Botão de compartilhamento
 *   - CA5: Pix Copia e Cola
 */

import React, { useState, useCallback } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  TextInput,
  ScrollView,
  Alert,
  Share,
  Clipboard,
  AccessibilityInfo,
} from 'react-native';
import QRCode from 'react-native-qrcode-svg';

type Mode = 'send' | 'receive';

interface Props {
  navigation: any;
  route: any;
}

const QrCodeScreen: React.FC<Props> = ({ navigation, route }) => {
  const initialMode: Mode = route.params?.mode || 'receive';
  const [mode, setMode] = useState<Mode>(initialMode);

  // Modo recebimento (US17)
  const [pixKey] = useState('usuario@email.com'); // Chave principal do usuário
  const [amount, setAmount] = useState('');
  const [qrCodeValue, setQrCodeValue] = useState('');
  const [pixCopyPaste, setPixCopyPaste] = useState('');

  // Modo envio (US06)
  const [copyPasteText, setCopyPasteText] = useState('');
  const [isGenerating, setIsGenerating] = useState(false);

  /**
   * US17 CA3: Gerar QR Code com valor opcional.
   */
  const handleGenerateQrCode = useCallback(async () => {
    setIsGenerating(true);
    try {
      // Em produção: chamar API para gerar QR Code dinâmico
      const amountValue = amount ? parseFloat(amount.replace(',', '.')) : undefined;
      const payload = buildPixPayload(pixKey, amountValue);
      setQrCodeValue(payload);
      setPixCopyPaste(payload);

      AccessibilityInfo.announceForAccessibility(
        'QR Code gerado com sucesso. Use o botão compartilhar para enviar.'
      );
    } catch (error) {
      Alert.alert('Erro', 'Não foi possível gerar o QR Code. Tente novamente.');
    } finally {
      setIsGenerating(false);
    }
  }, [pixKey, amount]);

  /**
   * US17 CA4: Compartilhar QR Code via apps do dispositivo.
   */
  const handleShare = useCallback(async () => {
    try {
      await Share.share({
        message: `Meu código Pix para recebimento:\n\n${pixCopyPaste}`,
        title: 'Meu QR Code Pix - SeuPix',
      });
    } catch (error) {
      Alert.alert('Erro', 'Não foi possível compartilhar o QR Code.');
    }
  }, [pixCopyPaste]);

  /**
   * US17 CA5 / US06 CA5: Copiar código Pix Copia e Cola.
   */
  const handleCopyPixCode = useCallback(() => {
    Clipboard.setString(pixCopyPaste);
    AccessibilityInfo.announceForAccessibility('Código Pix copiado para a área de transferência');
    Alert.alert('Copiado!', 'Código Pix copiado para a área de transferência.');
  }, [pixCopyPaste]);

  /**
   * US06 CA5: Colar código Pix Copia e Cola.
   */
  const handlePasteCopyPaste = useCallback(async () => {
    const text = await Clipboard.getString();
    if (text) {
      setCopyPasteText(text);
    } else {
      Alert.alert('Área de transferência vazia', 'Copie o código Pix antes de colar.');
    }
  }, []);

  /**
   * US06 CA5: Processar Pix Copia e Cola.
   */
  const handleProcessCopyPaste = useCallback(() => {
    if (!copyPasteText.trim()) {
      Alert.alert('Campo vazio', 'Cole o código Pix antes de continuar.');
      return;
    }
    // Em produção: decodificar e validar o payload
    navigation.navigate('PixConfirm', {
      transferData: {
        qrCodeData: copyPasteText,
        initiationType: 'COPY_PASTE',
      },
    });
  }, [copyPasteText, navigation]);

  /** Constrói payload Pix simplificado */
  const buildPixPayload = (key: string, value?: number): string => {
    let payload = `000201010212260014BR.GOV.BCB.PIX01${key.length.toString().padStart(2, '0')}${key}52040000530398654`;
    if (value) {
      const amountStr = value.toFixed(2);
      payload += `${amountStr.length.toString().padStart(2, '0')}${amountStr}`;
    }
    payload += '5802BR6304ABCD';
    return payload;
  };

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      {/* Seletor de modo */}
      <View style={styles.modeSelector}>
        <TouchableOpacity
          style={[styles.modeButton, mode === 'receive' && styles.modeButtonActive]}
          onPress={() => setMode('receive')}
          accessibilityRole="button"
          accessibilityLabel="Receber Pix"
          accessibilityState={{ selected: mode === 'receive' }}
        >
          <Text style={[styles.modeButtonText, mode === 'receive' && styles.modeButtonTextActive]}>
            Receber
          </Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.modeButton, mode === 'send' && styles.modeButtonActive]}
          onPress={() => setMode('send')}
          accessibilityRole="button"
          accessibilityLabel="Enviar Pix por QR Code"
          accessibilityState={{ selected: mode === 'send' }}
        >
          <Text style={[styles.modeButtonText, mode === 'send' && styles.modeButtonTextActive]}>
            Enviar
          </Text>
        </TouchableOpacity>
      </View>

      {/* ============================================================ */}
      {/* US17: Modo Recebimento */}
      {/* ============================================================ */}
      {mode === 'receive' && (
        <View>
          <Text style={styles.sectionTitle}>Receber Pix</Text>

          {/* US17 CA1: Chave Pix principal */}
          <View style={styles.pixKeyCard}>
            <Text style={styles.pixKeyLabel}>Sua chave Pix</Text>
            <Text style={styles.pixKeyValue} accessibilityRole="text">
              {pixKey}
            </Text>
          </View>

          {/* US17 CA3: Campo de valor opcional */}
          <View style={styles.amountContainer}>
            <Text style={styles.label}>Valor (opcional)</Text>
            <View style={styles.amountInputWrapper}>
              <Text style={styles.currencySymbol}>R$</Text>
              <TextInput
                style={styles.amountInput}
                value={amount}
                onChangeText={setAmount}
                keyboardType="decimal-pad"
                placeholder="0,00"
                placeholderTextColor="#999"
                accessibilityLabel="Digite o valor a receber (opcional)"
                accessibilityHint="Deixe em branco para receber qualquer valor"
              />
            </View>
          </View>

          <TouchableOpacity
            style={styles.generateButton}
            onPress={handleGenerateQrCode}
            disabled={isGenerating}
            accessibilityRole="button"
            accessibilityLabel="Gerar QR Code"
          >
            <Text style={styles.generateButtonText}>
              {isGenerating ? 'Gerando...' : 'Gerar QR Code'}
            </Text>
          </TouchableOpacity>

          {/* US17 CA2: QR Code ampliado no centro da tela */}
          {qrCodeValue !== '' && (
            <View style={styles.qrCodeContainer}>
              <QRCode
                value={qrCodeValue}
                size={280}
                backgroundColor="white"
                color="black"
              />

              {/* US17 CA4: Botão de compartilhamento */}
              <TouchableOpacity
                style={styles.shareButton}
                onPress={handleShare}
                accessibilityRole="button"
                accessibilityLabel="Compartilhar QR Code"
              >
                <Text style={styles.shareButtonText}>📤 Compartilhar QR Code</Text>
              </TouchableOpacity>

              {/* US17 CA5: Pix Copia e Cola */}
              <TouchableOpacity
                style={styles.copyButton}
                onPress={handleCopyPixCode}
                accessibilityRole="button"
                accessibilityLabel="Copiar código Pix Copia e Cola"
              >
                <Text style={styles.copyButtonText}>📋 Copiar Pix Copia e Cola</Text>
              </TouchableOpacity>
            </View>
          )}
        </View>
      )}

      {/* ============================================================ */}
      {/* US06: Modo Envio via QR Code */}
      {/* ============================================================ */}
      {mode === 'send' && (
        <View>
          <Text style={styles.sectionTitle}>Enviar via QR Code</Text>

          {/* US06 CA1: Botão para abrir câmera */}
          <TouchableOpacity
            style={styles.cameraButton}
            onPress={() => navigation.navigate('Camera', { mode: 'qrcode' })}
            accessibilityRole="button"
            accessibilityLabel="Abrir câmera para ler QR Code"
          >
            <Text style={styles.cameraIcon}>📷</Text>
            <Text style={styles.cameraButtonText}>Ler QR Code com a Câmera</Text>
          </TouchableOpacity>

          <View style={styles.divider}>
            <View style={styles.dividerLine} />
            <Text style={styles.dividerText}>ou</Text>
            <View style={styles.dividerLine} />
          </View>

          {/* US06 CA5: Pix Copia e Cola */}
          <Text style={styles.label}>Pix Copia e Cola</Text>
          <TextInput
            style={styles.copyPasteInput}
            value={copyPasteText}
            onChangeText={setCopyPasteText}
            placeholder="Cole o código Pix aqui"
            placeholderTextColor="#999"
            multiline
            numberOfLines={3}
            accessibilityLabel="Campo para colar código Pix Copia e Cola"
          />

          <View style={styles.copyPasteButtons}>
            <TouchableOpacity
              style={styles.pasteButton}
              onPress={handlePasteCopyPaste}
              accessibilityRole="button"
              accessibilityLabel="Colar da área de transferência"
            >
              <Text style={styles.pasteButtonText}>📋 Colar</Text>
            </TouchableOpacity>

            <TouchableOpacity
              style={[styles.processButton, !copyPasteText && styles.processButtonDisabled]}
              onPress={handleProcessCopyPaste}
              disabled={!copyPasteText}
              accessibilityRole="button"
              accessibilityLabel="Continuar com o código Pix"
            >
              <Text style={styles.processButtonText}>Continuar</Text>
            </TouchableOpacity>
          </View>
        </View>
      )}
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: '#F5F5F5' },
  content: { padding: 20, paddingBottom: 40 },

  modeSelector: {
    flexDirection: 'row',
    backgroundColor: '#E0E0E0',
    borderRadius: 12,
    padding: 4,
    marginBottom: 24,
  },
  modeButton: {
    flex: 1,
    paddingVertical: 12,
    alignItems: 'center',
    borderRadius: 10,
  },
  modeButtonActive: { backgroundColor: '#1565C0' },
  modeButtonText: { fontSize: 18, fontWeight: '600', color: '#666' },
  modeButtonTextActive: { color: '#FFF' },

  sectionTitle: { fontSize: 22, fontWeight: 'bold', color: '#1A1A1A', marginBottom: 20 },

  pixKeyCard: {
    backgroundColor: '#FFF',
    borderRadius: 12,
    padding: 16,
    marginBottom: 16,
  },
  pixKeyLabel: { fontSize: 14, color: '#666', marginBottom: 4 },
  pixKeyValue: { fontSize: 20, fontWeight: 'bold', color: '#1565C0' },

  label: { fontSize: 18, fontWeight: '600', color: '#333', marginBottom: 8 },

  amountContainer: { marginBottom: 16 },
  amountInputWrapper: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: '#FFF',
    borderRadius: 12,
    borderWidth: 2,
    borderColor: '#E0E0E0',
    paddingHorizontal: 16,
  },
  currencySymbol: { fontSize: 22, fontWeight: 'bold', color: '#333', marginRight: 8 },
  amountInput: { flex: 1, fontSize: 28, fontWeight: 'bold', color: '#1A1A1A', paddingVertical: 14 },

  generateButton: {
    backgroundColor: '#1565C0',
    borderRadius: 12,
    paddingVertical: 18,
    alignItems: 'center',
    marginBottom: 24,
  },
  generateButtonText: { fontSize: 20, fontWeight: 'bold', color: '#FFF' },

  // US17 CA2: QR Code ampliado
  qrCodeContainer: { alignItems: 'center', gap: 16 },

  shareButton: {
    backgroundColor: '#2E7D32',
    borderRadius: 12,
    paddingVertical: 16,
    paddingHorizontal: 32,
    alignItems: 'center',
    width: '100%',
  },
  shareButtonText: { fontSize: 18, fontWeight: 'bold', color: '#FFF' },

  copyButton: {
    backgroundColor: '#FFF',
    borderRadius: 12,
    paddingVertical: 16,
    paddingHorizontal: 32,
    alignItems: 'center',
    width: '100%',
    borderWidth: 2,
    borderColor: '#1565C0',
  },
  copyButtonText: { fontSize: 18, fontWeight: '600', color: '#1565C0' },

  cameraButton: {
    backgroundColor: '#1565C0',
    borderRadius: 12,
    paddingVertical: 24,
    alignItems: 'center',
    marginBottom: 24,
    gap: 8,
  },
  cameraIcon: { fontSize: 40 },
  cameraButtonText: { fontSize: 20, fontWeight: 'bold', color: '#FFF' },

  divider: {
    flexDirection: 'row',
    alignItems: 'center',
    marginBottom: 20,
    gap: 12,
  },
  dividerLine: { flex: 1, height: 1, backgroundColor: '#CCC' },
  dividerText: { fontSize: 16, color: '#999' },

  copyPasteInput: {
    backgroundColor: '#FFF',
    borderRadius: 12,
    borderWidth: 2,
    borderColor: '#E0E0E0',
    padding: 16,
    fontSize: 16,
    color: '#333',
    marginBottom: 12,
    minHeight: 80,
    textAlignVertical: 'top',
  },

  copyPasteButtons: { flexDirection: 'row', gap: 12 },
  pasteButton: {
    flex: 1,
    backgroundColor: '#FFF',
    borderRadius: 12,
    paddingVertical: 16,
    alignItems: 'center',
    borderWidth: 2,
    borderColor: '#1565C0',
  },
  pasteButtonText: { fontSize: 18, fontWeight: '600', color: '#1565C0' },
  processButton: {
    flex: 2,
    backgroundColor: '#1565C0',
    borderRadius: 12,
    paddingVertical: 16,
    alignItems: 'center',
  },
  processButtonDisabled: { backgroundColor: '#9E9E9E' },
  processButtonText: { fontSize: 18, fontWeight: 'bold', color: '#FFF' },
});

export default QrCodeScreen;
