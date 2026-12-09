import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import {
  AppUser,
  CampusFaq,
  CampusNotification,
  Department,
  TicketCategory,
  TicketPersonalSummary,
} from '../types';
import { CAMPUS_FAQS } from '../data/initialData';
import {
  ApiError,
  getStoredToken,
  registerUnauthorizedHandler,
  setStoredToken,
} from '../api/client';
import {
  authApi,
  MessageResponse,
  notificationsApi,
  referenceApi,
  ticketsApi,
} from '../api/endpoints';

export interface FlashMessage {
  type: 'success' | 'error';
  text: string;
}

interface AppContextType {
  currentUser: AppUser | null;
  authChecking: boolean;
  departments: Department[];
  categories: TicketCategory[];
  personalSummary: TicketPersonalSummary;
  notifications: CampusNotification[];
  unreadNotificationCount: number;
  faqs: CampusFaq[];
  flashMessage: FlashMessage | null;
  setFlashMessage: (msg: FlashMessage | null) => void;
  showFlash: (type: 'success' | 'error', text: string) => void;
  login: (email: string, password: string) => Promise<AppUser>;
  register: (fullName: string, email: string, password: string) => Promise<AppUser>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<AppUser | null>;
  resendVerificationEmail: (email?: string) => Promise<MessageResponse>;
  refreshWorkspaceMetadata: () => Promise<void>;
  refreshSummary: () => Promise<void>;
  refreshNotifications: () => Promise<void>;
  markNotificationRead: (id: string) => Promise<void>;
  markAllNotificationsRead: () => Promise<void>;
}

const EMPTY_SUMMARY: TicketPersonalSummary = {
  totalTickets: 0,
  openTickets: 0,
  resolvedTickets: 0,
  overdueTickets: 0,
};

const AppContext = createContext<AppContextType | null>(null);

export const AppProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [currentUser, setCurrentUser] = useState<AppUser | null>(null);
  const [authChecking, setAuthChecking] = useState<boolean>(() => Boolean(getStoredToken()));
  const [departments, setDepartments] = useState<Department[]>([]);
  const [categories, setCategories] = useState<TicketCategory[]>([]);
  const [personalSummary, setPersonalSummary] = useState<TicketPersonalSummary>(EMPTY_SUMMARY);
  const [notifications, setNotifications] = useState<CampusNotification[]>([]);
  const [unreadNotificationCount, setUnreadNotificationCount] = useState<number>(0);
  const [faqs] = useState<CampusFaq[]>(CAMPUS_FAQS);
  const [flashMessage, setFlashMessage] = useState<FlashMessage | null>(null);

  const showFlash = useCallback((type: 'success' | 'error', text: string) => {
    setFlashMessage({ type, text });
  }, []);

  const clearSessionState = useCallback(() => {
    setStoredToken(null);
    setCurrentUser(null);
    setDepartments([]);
    setCategories([]);
    setPersonalSummary(EMPTY_SUMMARY);
    setNotifications([]);
    setUnreadNotificationCount(0);
  }, []);

  const refreshSummary = useCallback(async () => {
    if (!getStoredToken()) return;
    try {
      const summary = await ticketsApi.summary(false);
      setPersonalSummary(summary);
    } catch {
      // Errors are surfaced by active views if needed
    }
  }, []);

  const refreshNotifications = useCallback(async () => {
    if (!getStoredToken()) return;
    try {
      const inbox = await notificationsApi.getInbox(0, 10);
      setNotifications(inbox.notifications.content);
      setUnreadNotificationCount(inbox.unreadCount);
    } catch {
      // Non-blocking background refresh
    }
  }, []);

  const refreshWorkspaceMetadata = useCallback(async () => {
    if (!getStoredToken()) return;
    const [depts, cats, summary, inbox] = await Promise.all([
      referenceApi.listDepartments(),
      referenceApi.listCategories(),
      ticketsApi.summary(false),
      notificationsApi.getInbox(0, 10),
    ]);
    setDepartments(depts);
    setCategories(cats);
    setPersonalSummary(summary);
    setNotifications(inbox.notifications.content);
    setUnreadNotificationCount(inbox.unreadCount);
  }, []);

  // Register global 401 handler
  useEffect(() => {
    registerUnauthorizedHandler(() => {
      clearSessionState();
      setFlashMessage({
        type: 'error',
        text: 'Your session expired or was revoked. Please sign in again.',
      });
    });
  }, [clearSessionState]);

  // Restore authenticated session from JWT on app boot
  useEffect(() => {
    const token = getStoredToken();
    if (!token) {
      setAuthChecking(false);
      return;
    }

    let cancelled = false;
    (async () => {
      try {
        const profile = await authApi.me();
        if (cancelled) return;
        setCurrentUser(profile);
        await refreshWorkspaceMetadata();
      } catch (err) {
        if (cancelled) return;
        clearSessionState();
        if (err instanceof ApiError && err.status !== 401) {
          setFlashMessage({ type: 'error', text: err.message });
        }
      } finally {
        if (!cancelled) {
          setAuthChecking(false);
        }
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [clearSessionState, refreshWorkspaceMetadata]);

  // Auto-dismiss flash banner after 5 seconds
  useEffect(() => {
    if (!flashMessage) return;
    const timer = setTimeout(() => setFlashMessage(null), 5000);
    return () => clearTimeout(timer);
  }, [flashMessage]);

  const refreshProfile = useCallback(async (): Promise<AppUser | null> => {
    if (!getStoredToken()) return null;
    try {
      const profile = await authApi.me();
      setCurrentUser(profile);
      return profile;
    } catch {
      return null;
    }
  }, []);

  const resendVerificationEmail = useCallback(
    async (email?: string): Promise<MessageResponse> => {
      const res = await authApi.resendVerification(email);
      if (res.emailDelivery && !res.emailDelivery.sent) {
        showFlash('error', res.emailDelivery.message || res.message);
      } else {
        showFlash('success', res.message || 'Verification email sent.');
      }
      return res;
    },
    [showFlash]
  );

  const login = async (email: string, password: string): Promise<AppUser> => {
    const auth = await authApi.login({ email: email.trim(), password });
    setStoredToken(auth.accessToken);
    setCurrentUser(auth.user);
    await refreshWorkspaceMetadata();
    showFlash('success', `Welcome back, ${auth.user.fullName}.`);
    return auth.user;
  };

  const register = async (fullName: string, email: string, password: string): Promise<AppUser> => {
    const auth = await authApi.register({
      fullName: fullName.trim(),
      email: email.trim(),
      password,
    });
    setStoredToken(auth.accessToken);
    setCurrentUser(auth.user);
    await refreshWorkspaceMetadata();
    if (auth.emailDelivery && !auth.emailDelivery.sent) {
      showFlash(
        'error',
        `Account created, but verification email could not be delivered: ${auth.emailDelivery.message}`
      );
    } else {
      showFlash(
        'success',
        auth.emailDelivery?.message ||
          `Account created for ${auth.user.fullName}. Please verify your email address via the link sent to your inbox.`
      );
    }
    return auth.user;
  };

  const logout = async (): Promise<void> => {
    try {
      if (getStoredToken()) {
        await authApi.logout();
      }
    } catch {
      // Clear local session regardless of server response
    } finally {
      clearSessionState();
      showFlash('success', 'You have signed out cleanly.');
    }
  };

  const markNotificationRead = async (id: string): Promise<void> => {
    const updated = await notificationsApi.markRead(id);
    setNotifications((prev) => prev.map((n) => (n.id === id ? updated : n)));
    setUnreadNotificationCount((prev) => Math.max(0, prev - 1));
  };

  const markAllNotificationsRead = async (): Promise<void> => {
    await notificationsApi.markAllRead();
    setNotifications((prev) => prev.map((n) => ({ ...n, read: true })));
    setUnreadNotificationCount(0);
  };

  return (
    <AppContext.Provider
      value={{
        currentUser,
        authChecking,
        departments,
        categories,
        personalSummary,
        notifications,
        unreadNotificationCount,
        faqs,
        flashMessage,
        setFlashMessage,
        showFlash,
        login,
        register,
        logout,
        refreshProfile,
        resendVerificationEmail,
        refreshWorkspaceMetadata,
        refreshSummary,
        refreshNotifications,
        markNotificationRead,
        markAllNotificationsRead,
      }}
    >
      {children}
    </AppContext.Provider>
  );
};

export const useApp = () => {
  const context = useContext(AppContext);
  if (!context) {
    throw new Error('useApp must be used within an AppProvider');
  }
  return context;
};
