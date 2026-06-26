/**
 * Serviço de API do SeuPix Mobile.
 * Centraliza todas as chamadas aos microsserviços back-end.
 */

import axios, { AxiosInstance, AxiosRequestConfig } from 'axios';

const API_BASE_URL = __DEV__
  ? 'http://localhost:8080/v1'
  : 'https://api.seupix.com.br/v1';

/** Instância Axios com configurações base */
const createApiInstance = (): AxiosInstance => {
  const instance = axios.create({
    baseURL: API_BASE_URL,
    timeout: 15000,
    headers: {
      'Content-Type': 'application/json',
      'Accept': 'application/json',
    },
  });

  // Interceptor de request: adicionar token JWT
  instance.interceptors.request.use(
    async (config) => {
      const token = await getStoredToken();
      if (token) {
        config.headers.Authorization = `Bearer ${token}`;
      }
      return config;
    },
    (error) => Promise.reject(error)
  );

  // Interceptor de response: tratar erros globais
  instance.interceptors.response.use(
    (response) => response,
    async (error) => {
      if (error.response?.status === 401) {
        // Token expirado — redirecionar para login
        await clearStoredToken();
        // Em produção: navegar para tela de login
      }
      return Promise.reject(error);
    }
  );

  return instance;
};

const api = createApiInstance();

// ============================================================
// Auth API (US01, US02, US03, US09)
// ============================================================

export const authApi = {
  /** US01: Cadastro de usuário */
  register: (data: {
    name: string;
    cpf: string;
    email: string;
    phone: string;
    password: string;
    birthDate: string;
  }) => api.post('/auth/register', data),

  /** US02: Login com biometria ou senha */
  login: (data: { credential: string; password?: string; biometricToken?: string }) =>
    api.post('/auth/login', data),

  /** US03: Cadastro de chave Pix */
  registerPixKey: (data: { keyType: string; keyValue: string }) =>
    api.post('/auth/pix-keys', data),

  /** US09: Verificar MFA (especialista de suporte) */
  verifyMfa: (data: { code: string; type: 'TOTP' | 'SMS' }) =>
    api.post('/auth/mfa/verify', data),
};

// ============================================================
// Pix API (US05, US06, US07, US13, US14, US15, US16, US17)
// ============================================================

export const pixApi = {
  /** US05: Consultar destinatário no DICT */
  lookupRecipient: (pixKey: string) =>
    api.get('/pix/recipient', { params: { pixKey } }),

  /** US05, US07, US14: Iniciar transferência */
  initiateTransfer: (data: {
    senderPixKey: string;
    receiverPixKey: string;
    amount: number;
    description?: string;
    initiationType?: string;
    qrCodeData?: string;
  }) => api.post('/pix/transfer', data),

  /** US05 CA2: Confirmar transferência */
  confirmTransfer: (transactionId: string, confirmedDespiteRisk: boolean) =>
    api.post(`/pix/transfer/${transactionId}/confirm`, null, {
      params: { confirmedDespiteRisk },
    }),

  /** US17: Gerar QR Code para recebimento */
  generateReceivingQrCode: (pixKey: string, amount?: number) =>
    api.get('/pix/qrcode/receive', { params: { pixKey, amount } }),

  /** US06: Decodificar QR Code */
  decodeQrCode: (qrCodeData: string) =>
    api.post('/pix/qrcode/decode', null, { params: { qrCodeData } }),

  /** US16: Extrato de transações */
  getStatement: (page = 0, size = 20) =>
    api.get('/pix/statement', { params: { page, size } }),

  /** US13: Obter comprovante */
  getReceipt: (transactionId: string) =>
    api.get(`/pix/transactions/${transactionId}/receipt`),
};

// ============================================================
// Assisted Account API (US19-US31)
// ============================================================

export const assistedApi = {
  /** US28: Ativar modo assistido */
  activateAssistedMode: (lgpdConsent: boolean) =>
    api.post('/assisted/activate', null, { params: { lgpdConsent } }),

  /** US29: Gerar código para responsável */
  generateAddResponsibleCode: (validationType: 'CODE' | 'QR_CODE' | 'LINK') =>
    api.post('/assisted/responsible/generate', null, { params: { validationType } }),

  /** US22, US29: Aceitar convite de responsável */
  acceptResponsibleInvitation: (tutorName: string, validationCode: string) =>
    api.post('/assisted/responsible/accept', null, { params: { tutorName, validationCode } }),

  /** US30: Remover responsável */
  removeResponsible: (tutorUserId: string) =>
    api.delete(`/assisted/responsible/${tutorUserId}`),

  /** US31: Configurar nível de acesso */
  configureAccessLevel: (tutorUserId: string, accessLevel: string, customPermissions?: string) =>
    api.patch(`/assisted/responsible/${tutorUserId}/access-level`, null, {
      params: { accessLevel, customPermissions },
    }),

  /** US21: Iniciar sessão do tutor */
  startTutorSession: (elderlyUserId: string) =>
    api.post('/assisted/session/start', null, { params: { elderlyUserId } }),

  /** US20: Configurar notificações */
  configureNotifications: (elderlyUserId: string, minValue: number) =>
    api.patch('/assisted/notifications', null, { params: { elderlyUserId, minValue } }),

  /** US26: Enviar aviso de transação suspeita */
  sendSuspiciousAlert: (data: {
    elderlyUserId: string;
    tutorName: string;
    transactionId?: string;
    amount?: number;
    description: string;
  }) => api.post('/assisted/alerts', null, { params: data }),
};

// ============================================================
// Support API (US08, US09, US34)
// ============================================================

export const supportApi = {
  /** US08: Iniciar sessão de suporte */
  initiateSupportSession: (userId: string, userConsentGiven: boolean) =>
    api.post('/support/session', null, { params: { userId, userConsentGiven } }),

  /** US34: Exportar extratos */
  exportStatements: (filters: {
    startDate: string;
    endDate: string;
    transactionType?: string;
    status?: string;
    userId?: string;
    massExport?: boolean;
  }) => api.post('/support/export', null, { params: filters }),
};

// ============================================================
// Helpers
// ============================================================

const getStoredToken = async (): Promise<string | null> => {
  try {
    const AsyncStorage = require('@react-native-async-storage/async-storage').default;
    return await AsyncStorage.getItem('@seupix:token');
  } catch {
    return null;
  }
};

const clearStoredToken = async (): Promise<void> => {
  try {
    const AsyncStorage = require('@react-native-async-storage/async-storage').default;
    await AsyncStorage.removeItem('@seupix:token');
  } catch {
    // Ignorar erros de storage
  }
};

export default api;
