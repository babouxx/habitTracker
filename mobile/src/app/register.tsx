import { AuthForm } from '@/components/auth-form';
import { register } from '@/lib/auth';

export default function RegisterScreen() {
  return (
    <AuthForm
      title="Créer un compte"
      submitLabel="Créer le compte"
      onSubmit={register}
      switchHref="/login"
      switchLabel="Déjà un compte ? Se connecter"
    />
  );
}
