import { AuthForm } from '@/components/auth-form';
import { login } from '@/lib/auth';

export default function LoginScreen() {
  return (
    <AuthForm
      title="Connexion"
      submitLabel="Se connecter"
      onSubmit={login}
      switchHref="/register"
      switchLabel="Pas encore de compte ? Créer un compte"
    />
  );
}
