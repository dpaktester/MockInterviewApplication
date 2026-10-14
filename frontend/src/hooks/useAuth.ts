import { useContext } from 'react';
import {
  AuthContext,
  type AuthContextValue,
} from '../contexts/authContextValue';

/** The signed-in user and the role helpers, from the nearest provider. */
export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth must be used inside an <AuthProvider>.');
  }
  return context;
}
