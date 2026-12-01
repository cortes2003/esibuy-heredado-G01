import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { AuthService, CONFIGURAR, ErrorAutenticacion, TERCER_FACTOR } from '../core/auth.service';
import { Login } from './login';

describe('Login', () => {
  const auth = {
    login: vi.fn(),
    verificarSegundoFactor: vi.fn(),
    verificarTercerFactor: vi.fn(),
    reenviarTercerFactor: vi.fn(),
    estadoConfiguracion: vi.fn(),
    iniciarConfiguracionDosFactores: vi.fn(),
    confirmarConfiguracionDosFactores: vi.fn(),
    enviarCodigoConfiguracion: vi.fn(),
    confirmarCodigoConfiguracion: vi.fn(),
    completarConfiguracion: vi.fn(),
  };

  beforeEach(async () => {
    auth.login.mockReset();
    auth.verificarSegundoFactor.mockReset();
    auth.verificarTercerFactor.mockReset();
    auth.reenviarTercerFactor.mockReset();
    auth.estadoConfiguracion.mockReset();
    auth.iniciarConfiguracionDosFactores.mockReset();
    auth.confirmarConfiguracionDosFactores.mockReset();
    auth.enviarCodigoConfiguracion.mockReset();
    auth.confirmarCodigoConfiguracion.mockReset();
    auth.completarConfiguracion.mockReset();
    await TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    }).compileComponents();
  });

  function crear() {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    return {
      fixture,
      componente: fixture.componentInstance,
      html: fixture.nativeElement as HTMLElement,
    };
  }

  async function enviar(correo = 'ana@ejemplo.es', contrasena = 'Clave-segura-1') {
    const vista = crear();
    vista.componente.correo = correo;
    vista.componente.contrasena = contrasena;
    await vista.componente.enviar(new Event('submit'));
    vista.fixture.detectChanges();
    return vista;
  }

  it('el botón del ojo alterna entre ocultar y mostrar la contraseña', () => {
    const { fixture, html } = crear();
    const campo = html.querySelector('input[name="contrasena"]') as HTMLInputElement;
    const ojo = html.querySelector('.ver-contrasena') as HTMLButtonElement;

    expect(campo.type).toBe('password');

    ojo.click();
    fixture.detectChanges();
    expect(campo.type).toBe('text');

    ojo.click();
    fixture.detectChanges();
    expect(campo.type).toBe('password');
  });

  it('no ofrece "recordar dispositivo": el backend no lo admite', () => {
    const { html } = crear();
    expect(html.querySelector('input[type="checkbox"]')).toBeNull();
  });

  it('con credenciales correctas inicia sesión y lleva al cliente a su página', async () => {
    auth.login.mockResolvedValue({ id: '1', email: 'ana@ejemplo.es', nombre: 'Ana', rol: 'CLIENTE' });
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    const { componente } = await enviar(' ana@ejemplo.es ');

    expect(auth.login).toHaveBeenCalledWith('ana@ejemplo.es', 'Clave-segura-1');
    expect(navegar).toHaveBeenCalledWith('/cliente');
    expect(componente.contrasena).toBe('');
  });

  it('con credenciales incorrectas muestra un mensaje genérico y no navega', async () => {
    auth.login.mockRejectedValue(new ErrorAutenticacion('credenciales', 'Correo o contraseña incorrectos.'));
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    const { html } = await enviar();

    expect(html.querySelector('.error')?.textContent).toContain('Correo o contraseña incorrectos.');
    expect(navegar).not.toHaveBeenCalled();
  });

  it('muestra los errores de validación junto al campo afectado', async () => {
    auth.login.mockRejectedValue(
      new ErrorAutenticacion('validacion', 'Revisa los datos introducidos.', {
        errores: { email: ['FORMATO_INVALIDO'] },
      }),
    );

    const { html } = await enviar('no-es-un-correo');

    expect(html.querySelector('.error-campo')?.textContent).toContain('El formato no es válido.');
  });

  it('ante un bloqueo temporal muestra la cuenta atrás y desactiva el botón', async () => {
    auth.login.mockRejectedValue(
      new ErrorAutenticacion('bloqueado', 'Demasiados intentos.', { reintentarEnSegundos: 30 }),
    );

    const { componente, html } = await enviar();

    expect(componente.segundosRestantes()).toBe(30);
    expect(html.querySelector('.error')?.textContent).toContain('Vuelve a intentarlo en 30 s');
    expect(html.querySelector<HTMLButtonElement>('button[type="submit"]')?.disabled).toBe(true);
  });

  // HU-13 (CP-LOG-39): errores en el momento en que se cometen y estado de la cuenta
  it('credenciales incorrectas: el error se muestra en el primer paso y no se pasa al código 2FA', async () => {
    auth.login.mockRejectedValue(new ErrorAutenticacion('credenciales', 'Correo o contraseña incorrectos.'));

    const { componente, html } = await enviar();

    expect(componente.pideCodigo()).toBe(false);
    expect(html.querySelector('input[name="contrasena"]')).not.toBeNull();
    expect(html.querySelector('input[name="codigo"]')).toBeNull();
    expect(html.querySelector('.error')?.textContent).toContain('Correo o contraseña incorrectos.');
    expect(html.querySelector('.aviso-revision')).toBeNull();
  });

  it('cuenta en revisión: aviso descriptivo con los siguientes pasos, sin error genérico y sin pasar al 2FA', async () => {
    auth.login.mockRejectedValue(new ErrorAutenticacion('revision', 'Tu cuenta esta en proceso de revision.'));
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    const { componente, html } = await enviar();

    const aviso = html.querySelector('.aviso-revision');
    expect(aviso?.getAttribute('aria-live')).toBe('polite');
    expect(aviso?.textContent).toContain('en proceso de revisión');
    expect(aviso?.textContent).toContain('soporte');
    expect(html.querySelector('.error')).toBeNull();
    expect(componente.pideCodigo()).toBe(false);
    expect(html.querySelector('input[name="contrasena"]')).not.toBeNull();
    expect(navegar).not.toHaveBeenCalled();
  });

  it('el aviso de cuenta en revisión desaparece al volver a intentarlo', async () => {
    auth.login.mockRejectedValueOnce(new ErrorAutenticacion('revision', 'x'));
    const { componente, fixture, html } = await enviar();
    expect(html.querySelector('.aviso-revision')).not.toBeNull();

    auth.login.mockRejectedValueOnce(new ErrorAutenticacion('credenciales', 'Correo o contraseña incorrectos.'));
    await componente.enviar(new Event('submit'));
    fixture.detectChanges();

    expect(html.querySelector('.aviso-revision')).toBeNull();
    expect(html.querySelector('.error')).not.toBeNull();
  });

  // HU-14, T14.5 (CP-LOG-54 y CP-LOG-81 a CP-LOG-90): configuración forzada de factores
  describe('configuración forzada de factores (ADMIN y VENDEDOR)', () => {
    const QR = { uri: 'otpauth://totp/ESIBuy:admin?secret=ABC', secreto: 'ABC' };

    async function escribirCodigo(fixture: { detectChanges(): void; whenStable(): Promise<unknown> }, html: HTMLElement, valor: string) {
      await fixture.whenStable();
      fixture.detectChanges();
      const entrada = html.querySelector<HTMLInputElement>('input[name="codigoConfiguracion"]')!;
      entrada.value = valor;
      entrada.dispatchEvent(new Event('input'));
      await fixture.whenStable();
    }

    function enviarFormulario(fixture: { detectChanges(): void }, html: HTMLElement) {
      html.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    }

    async function enPasoDelQr(faltaTercero = true) {
      auth.login.mockResolvedValue(CONFIGURAR);
      auth.estadoConfiguracion.mockResolvedValue({ faltaDosFactores: true, faltaTercerFactor: faltaTercero });
      auth.iniciarConfiguracionDosFactores.mockResolvedValue(QR);
      const vista = await enviar();
      vista.fixture.detectChanges();
      return vista;
    }

    it('tras la contraseña, una cuenta sin factores no entra: se muestra el QR del 2FA, sin pedir el código ni navegar', async () => { // CP-LOG-54
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

      const { componente, html } = await enPasoDelQr();

      expect(componente.configurando()).toBe('qr');
      expect(html.querySelector('app-qr-dos-factores')).not.toBeNull();
      expect(html.querySelector('input[name="contrasena"]')).toBeNull();
      expect(Array.from(html.querySelectorAll('.ceja')).map((e) => e.textContent).join(' ')).toContain('Seguridad obligatoria');
      expect(componente.pideCodigo()).toBe(false);
      expect(navegar).not.toHaveBeenCalled();
    });

    it('el primer código de la aplicación activa el 2FA y muestra los códigos de recuperación hasta que se confirma que se guardaron', async () => { // CP-LOG-81
      auth.confirmarConfiguracionDosFactores.mockResolvedValue(['ABCD-EFGH-IJKL-MNOP']);
      const { componente, fixture, html } = await enPasoDelQr();

      await escribirCodigo(fixture, html, '123456');
      await componente.confirmarConfiguracionDosFactores(new Event('submit'));
      fixture.detectChanges();

      expect(auth.confirmarConfiguracionDosFactores).toHaveBeenCalledWith('123456');
      expect(componente.configurando()).toBe('codigos');
      expect(componente.codigosRecuperacion()).toEqual(['ABCD-EFGH-IJKL-MNOP']);
      expect(html.querySelector<HTMLButtonElement>('button.btn-coral')?.disabled).toBe(true);
    });

    it('con los códigos guardados se sigue con el código del correo, que se manda al continuar', async () => { // CP-LOG-82
      auth.confirmarConfiguracionDosFactores.mockResolvedValue(['ABCD-EFGH-IJKL-MNOP']);
      auth.enviarCodigoConfiguracion.mockResolvedValue(undefined);
      const { componente, fixture, html } = await enPasoDelQr();
      await escribirCodigo(fixture, html, '123456');
      await componente.confirmarConfiguracionDosFactores(new Event('submit'));

      await componente.continuarConfiguracion();
      fixture.detectChanges();

      expect(auth.enviarCodigoConfiguracion).toHaveBeenCalledTimes(1);
      expect(componente.configurando()).toBe('correo');
      expect(componente.codigosRecuperacion()).toEqual([]);
      expect(html.querySelector('input[name="codigoConfiguracion"]')).not.toBeNull();
    });

    it('el código del correo confirma el 3FA, completa la configuración y lleva a la zona del rol', async () => { // CP-LOG-83
      auth.confirmarConfiguracionDosFactores.mockResolvedValue(['ABCD-EFGH-IJKL-MNOP']);
      auth.enviarCodigoConfiguracion.mockResolvedValue(undefined);
      auth.confirmarCodigoConfiguracion.mockResolvedValue(undefined);
      auth.completarConfiguracion.mockResolvedValue({ id: '1', email: 'a@e.es', nombre: 'A', rol: 'ADMIN' });
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
      const { componente, fixture, html } = await enPasoDelQr();
      await escribirCodigo(fixture, html, '123456');
      await componente.confirmarConfiguracionDosFactores(new Event('submit'));
      await componente.continuarConfiguracion();
      fixture.detectChanges();

      await escribirCodigo(fixture, html, '654321');
      await componente.confirmarCodigoConfiguracion(new Event('submit'));

      expect(auth.confirmarCodigoConfiguracion).toHaveBeenCalledWith('654321');
      expect(auth.completarConfiguracion).toHaveBeenCalledTimes(1);
      expect(navegar).toHaveBeenCalledWith('/admin/usuarios');
      expect(componente.configurando()).toBeNull();
    });

    it('si la cuenta ya tenía el 2FA y solo falta el 3FA, se salta el QR y se manda el código del correo', async () => { // CP-LOG-84
      auth.login.mockResolvedValue(null);
      auth.verificarSegundoFactor.mockResolvedValue(CONFIGURAR);
      auth.estadoConfiguracion.mockResolvedValue({ faltaDosFactores: false, faltaTercerFactor: true });
      auth.enviarCodigoConfiguracion.mockResolvedValue(undefined);
      const { componente, fixture, html } = await enviar();
      componente.codigo = '123456';

      await componente.enviarCodigo(new Event('submit'));
      fixture.detectChanges();

      expect(auth.iniciarConfiguracionDosFactores).not.toHaveBeenCalled();
      expect(componente.pideCodigo()).toBe(false);
      expect(componente.configurando()).toBe('correo');
      expect(html.querySelector('app-qr-dos-factores')).toBeNull();
    });

    it('si completar pide el código del login (la cuenta ya tenía el 3FA), pasa a ese paso en vez de navegar', async () => { // CP-LOG-85
      auth.login.mockResolvedValue(CONFIGURAR);
      auth.estadoConfiguracion.mockResolvedValue({ faltaDosFactores: false, faltaTercerFactor: false });
      auth.completarConfiguracion.mockResolvedValue(TERCER_FACTOR);
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

      const { componente } = await enviar();

      expect(componente.pideCorreo()).toBe(true);
      expect(componente.configurando()).toBeNull();
      expect(navegar).not.toHaveBeenCalled();
    });

    it('un código incorrecto mantiene el paso y se muestra junto al campo', async () => { // CP-LOG-86
      auth.confirmarConfiguracionDosFactores.mockRejectedValue(
        new ErrorAutenticacion('validacion', 'Revisa los datos.', { errores: { codigo: ['CODIGO_INCORRECTO'] } }),
      );
      const { componente, fixture, html } = await enPasoDelQr();
      await escribirCodigo(fixture, html, '000000');

      await componente.confirmarConfiguracionDosFactores(new Event('submit'));
      fixture.detectChanges();

      expect(componente.configurando()).toBe('qr');
      expect(html.querySelector('.error-campo')?.textContent).toContain('El código no es correcto');
    });

    it('si la configuración caduca, vuelve al inicio del login con el aviso', async () => { // CP-LOG-87
      auth.confirmarConfiguracionDosFactores.mockRejectedValue(
        new ErrorAutenticacion('desafio', 'La configuración ha caducado. Vuelve a iniciar sesión.'),
      );
      const { componente, fixture, html } = await enPasoDelQr();
      await escribirCodigo(fixture, html, '123456');

      await componente.confirmarConfiguracionDosFactores(new Event('submit'));
      fixture.detectChanges();

      expect(componente.configurando()).toBeNull();
      expect(html.querySelector('input[name="contrasena"]')).not.toBeNull();
      expect(html.querySelector('.error')?.textContent).toContain('caducado');
      expect(componente.activacion()).toBeNull();
    });

    it('si no se puede ni empezar la configuración, vuelve al inicio con el motivo', async () => { // CP-LOG-88
      auth.login.mockResolvedValue(CONFIGURAR);
      auth.estadoConfiguracion.mockRejectedValue(new ErrorAutenticacion('servidor', 'El servicio no está disponible.'));

      const { componente, html } = await enviar();

      expect(componente.configurando()).toBeNull();
      expect(html.querySelector('input[name="contrasena"]')).not.toBeNull();
      expect(html.querySelector('.error')?.textContent).toContain('no está disponible');
    });

    it('«enviar otro código» pide uno nuevo y lo avisa; «Cancelar» vuelve a la contraseña', async () => { // CP-LOG-89
      auth.login.mockResolvedValue(CONFIGURAR);
      auth.estadoConfiguracion.mockResolvedValue({ faltaDosFactores: false, faltaTercerFactor: true });
      auth.enviarCodigoConfiguracion.mockResolvedValue(undefined);
      const { componente, fixture, html } = await enviar();

      await componente.reenviarCodigoConfiguracion();
      fixture.detectChanges();

      expect(auth.enviarCodigoConfiguracion).toHaveBeenLastCalledWith(true);
      expect(html.querySelector('.exito')?.textContent).toContain('código nuevo');
      componente.volverALaContrasena();
      fixture.detectChanges();
      expect(componente.configurando()).toBeNull();
      expect(html.querySelector('input[name="contrasena"]')).not.toBeNull();
    });

    it('nunca navega ni muestra la zona del rol mientras la configuración no se completa', async () => { // CP-LOG-90
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

      const { componente } = await enPasoDelQr();

      expect(componente.configurando()).toBe('qr');
      expect(navegar).not.toHaveBeenCalled();
      expect(auth.completarConfiguracion).not.toHaveBeenCalled();
    });
  });

  // HU-14 (CP-LOG-60 a CP-LOG-66): tercer factor, el código que llega al correo
  describe('tercer paso (código por correo)', () => {
    async function enPasoDelCorreo() {
      auth.login.mockResolvedValue(TERCER_FACTOR);
      const vista = await enviar();
      expect(vista.componente.pideCorreo()).toBe(true);
      return vista;
    }

    it('cuenta con solo 3FA: tras la contraseña pide el código del correo, sin pedir el de la aplicación', async () => {
      const { componente, html } = await enPasoDelCorreo(); // CP-LOG-60

      expect(componente.pideCodigo()).toBe(false);
      expect(html.querySelector('input[name="codigoCorreo"]')).not.toBeNull();
      expect(html.querySelector('input[name="codigo"]')).toBeNull();
      expect(html.querySelector('input[name="contrasena"]')).toBeNull();
    });

    it('con 2FA y 3FA: el código de la aplicación lleva al paso del correo', async () => {
      auth.login.mockResolvedValue(null); // CP-LOG-61
      auth.verificarSegundoFactor.mockResolvedValue(TERCER_FACTOR);
      const { componente, fixture, html } = await enviar();
      componente.codigo = '123456';

      await componente.enviarCodigo(new Event('submit'));
      fixture.detectChanges();

      expect(componente.pideCodigo()).toBe(false);
      expect(componente.pideCorreo()).toBe(true);
      expect(html.querySelector('input[name="codigoCorreo"]')).not.toBeNull();
    });

    it('un código correcto crea la sesión y lleva a la zona del rol', async () => {
      auth.verificarTercerFactor.mockResolvedValue({ id: '1', email: 'a@e.es', nombre: 'A', rol: 'VENDEDOR' }); // CP-LOG-62
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
      const { componente } = await enPasoDelCorreo();
      componente.codigoCorreo = '048213';

      await componente.enviarCodigoCorreo(new Event('submit'));

      expect(auth.verificarTercerFactor).toHaveBeenCalledWith('048213');
      expect(navegar).toHaveBeenCalledWith('/vendedor/productos');
      expect(componente.codigoCorreo).toBe('');
    });

    it('un código incorrecto mantiene el paso y muestra el error junto al campo', async () => {
      auth.verificarTercerFactor.mockRejectedValue(
        new ErrorAutenticacion('validacion', 'Revisa los datos introducidos.', {
          errores: { codigo: ['CODIGO_INCORRECTO'] },
        }),
      ); // CP-LOG-63
      const { componente, fixture, html } = await enPasoDelCorreo();
      componente.codigoCorreo = '000000';

      await componente.enviarCodigoCorreo(new Event('submit'));
      fixture.detectChanges();

      expect(componente.pideCorreo()).toBe(true);
      expect(html.querySelector('input[name="codigoCorreo"]')).not.toBeNull();
      expect(html.querySelector('.error-campo')?.textContent).toContain('El código no es correcto');
    });

    it('al agotar los intentos o caducar vuelve al inicio del login', async () => {
      auth.verificarTercerFactor.mockRejectedValue(
        new ErrorAutenticacion('desafio', 'Se han agotado los intentos o el código ha caducado. Vuelve a iniciar sesión.'),
      ); // CP-LOG-64
      const { componente, fixture, html } = await enPasoDelCorreo();
      componente.codigoCorreo = '000000';

      await componente.enviarCodigoCorreo(new Event('submit'));
      fixture.detectChanges();

      expect(componente.pideCorreo()).toBe(false);
      expect(html.querySelector('input[name="contrasena"]')).not.toBeNull();
      expect(html.querySelector('.error')?.textContent).toContain('intentos');
      expect(componente.codigoCorreo).toBe('');
    });

    it('«enviar otro código» pide uno nuevo y lo avisa, sin salir del paso', async () => {
      auth.reenviarTercerFactor.mockResolvedValue(undefined); // CP-LOG-65
      const { componente, fixture, html } = await enPasoDelCorreo();

      await componente.reenviarCodigoCorreo();
      fixture.detectChanges();

      expect(auth.reenviarTercerFactor).toHaveBeenCalledTimes(1);
      expect(componente.pideCorreo()).toBe(true);
      expect(html.querySelector('.exito')?.textContent).toContain('código nuevo');
    });

    it('si es pronto para reenviar, avisa de que hay que esperar', async () => {
      auth.reenviarTercerFactor.mockRejectedValue(new ErrorAutenticacion('bloqueado', 'x', { reintentarEnSegundos: 40 })); // CP-LOG-66
      const { componente, fixture, html } = await enPasoDelCorreo();

      await componente.reenviarCodigoCorreo();
      fixture.detectChanges();

      expect(componente.pideCorreo()).toBe(true);
      expect(html.querySelector('.error')?.textContent).toContain('Espera un minuto');
    });
  });

  describe('segundo paso (2FA)', () => {
    async function enPasoDelCodigo() {
      auth.login.mockResolvedValue(null);
      const vista = await enviar();
      expect(vista.componente.pideCodigo()).toBe(true);
      return vista;
    }

    it('un código incorrecto mantiene al usuario en el paso del código y muestra el error junto al campo', async () => {
      auth.verificarSegundoFactor.mockRejectedValue(
        new ErrorAutenticacion('validacion', 'Revisa los datos introducidos.', {
          errores: { codigo: ['CODIGO_INCORRECTO'] },
        }),
      );
      const { componente, fixture, html } = await enPasoDelCodigo();
      componente.codigo = '000000';

      await componente.enviarCodigo(new Event('submit'));
      fixture.detectChanges();

      expect(componente.pideCodigo()).toBe(true);
      expect(html.querySelector('input[name="codigo"]')).not.toBeNull();
      expect(html.querySelector('.error-campo')?.textContent).toContain('El código no es correcto');
    });

    it('al agotar los intentos vuelve al inicio del login con el aviso', async () => {
      auth.verificarSegundoFactor.mockRejectedValue(
        new ErrorAutenticacion('desafio', 'Se han agotado los intentos o la verificación ha caducado. Vuelve a iniciar sesión.'),
      );
      const { componente, fixture, html } = await enPasoDelCodigo();
      componente.codigo = '000000';

      await componente.enviarCodigo(new Event('submit'));
      fixture.detectChanges();

      expect(componente.pideCodigo()).toBe(false);
      expect(html.querySelector('input[name="contrasena"]')).not.toBeNull();
      expect(html.querySelector('input[name="codigo"]')).toBeNull();
      expect(html.querySelector('.error')?.textContent).toContain('intentos');
      expect(componente.codigo).toBe('');
    });
  });

  it('ante un fallo del servidor muestra el código para el soporte', async () => {
    auth.login.mockRejectedValue(
      new ErrorAutenticacion('servidor', 'El servicio no está disponible.', { correlationId: 'abc-123' }),
    );

    const { html } = await enviar();

    expect(html.querySelector('.error')?.textContent).toContain('abc-123');
  });
});
