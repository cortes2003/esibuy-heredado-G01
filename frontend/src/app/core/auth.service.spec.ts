import { provideHttpClient, withInterceptors, HttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { apiInterceptor } from './api.interceptor';
import { AuthService, CONFIGURAR, ErrorAutenticacion, TERCER_FACTOR } from './auth.service';

const API = 'http://localhost:8080';
const USUARIO = { id: '665f1c2e', email: 'ana@ejemplo.es', nombre: 'Ana', rol: 'CLIENTE' as const };

// Deja que el servicio avance hasta su siguiente petición (usa promesas entre una y otra).
const esperar = () => new Promise<void>((resolver) => setTimeout(resolver, 0));

describe('AuthService', () => {
  let servicio: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([apiInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    servicio = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  // Atiende la petición del token CSRF que precede a toda petición que modifica datos.
  async function servirToken(token: string): Promise<void> {
    await esperar();
    http.expectOne(`${API}/api/auth/csrf`).flush({ token, headerName: 'X-CSRF-TOKEN' });
    await esperar();
  }

  async function iniciarSesion(): Promise<void> {
    const promesa = servicio.login(USUARIO.email, 'Clave-segura-1');
    await servirToken('token-1');
    http.expectOne(`${API}/api/auth/login`).flush({ ...USUARIO, mensaje: 'Inicio de sesion correcto' });
    await promesa;
  }

  describe('login', () => {
    // HU-14 (CP-LOG-53): un rol con factores obligatorios sin configurar no obtiene sesión
    it('si el rol exige factores sin configurar, no hay sesión y se pasa a configurarlos', async () => {
      const promesa = servicio.login('admin@ejemplo.es', 'Clave-segura-1');
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/login`).flush({
        configuracionRequerida: true,
        mensaje: 'Tu cuenta debe configurar la verificacion en dos pasos antes de poder entrar',
      });

      expect(await promesa).toBe(CONFIGURAR);
      expect(servicio.usuario()).toBeNull();
    });

    it('pide el token CSRF, envía solo email y contrasena con credenciales y guarda al usuario', async () => {
      const promesa = servicio.login(USUARIO.email, 'Clave-segura-1');
      await servirToken('token-1');

      const peticion = http.expectOne(`${API}/api/auth/login`);
      expect(peticion.request.method).toBe('POST');
      expect(peticion.request.headers.get('X-CSRF-TOKEN')).toBe('token-1');
      expect(peticion.request.withCredentials).toBe(true);
      expect(peticion.request.body).toEqual({ email: USUARIO.email, contrasena: 'Clave-segura-1' });
      peticion.flush({ ...USUARIO, mensaje: 'Inicio de sesion correcto' });

      expect(await promesa).toEqual(USUARIO);
      expect(servicio.usuario()).toEqual(USUARIO);
    });

    it('tras entrar descarta el token (la sesión se rota) y pide uno nuevo para la siguiente petición', async () => {
      await iniciarSesion();

      const promesa = servicio.logout();
      await servirToken('token-2');
      const logout = http.expectOne(`${API}/api/auth/logout`);
      expect(logout.request.headers.get('X-CSRF-TOKEN')).toBe('token-2');
      logout.flush(null, { status: 204, statusText: 'No Content' });
      await promesa;
    });

    it('si el servidor responde 403 pide un token nuevo y reintenta una sola vez', async () => {
      const promesa = servicio.login(USUARIO.email, 'Clave-segura-1');
      await servirToken('token-viejo');
      http.expectOne(`${API}/api/auth/login`).flush({}, { status: 403, statusText: 'Forbidden' });

      await servirToken('token-nuevo');
      const reintento = http.expectOne(`${API}/api/auth/login`);
      expect(reintento.request.headers.get('X-CSRF-TOKEN')).toBe('token-nuevo');
      reintento.flush({ ...USUARIO, mensaje: 'ok' });

      expect(await promesa).toEqual(USUARIO);
    });

    async function fallar(estado: number, cuerpo: object | null, cabeceras: Record<string, string> = {}) {
      const promesa = servicio.login(USUARIO.email, 'mala');
      const resultado = promesa.catch((error) => error);
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/login`).flush(cuerpo, { status: estado, statusText: 'Error', headers: cabeceras });
      const error = await resultado;
      expect(error).toBeInstanceOf(ErrorAutenticacion);
      expect(servicio.usuario()).toBeNull();
      return error as ErrorAutenticacion;
    }

    it('401: credenciales incorrectas, con un mensaje genérico', async () => {
      const error = await fallar(401, { mensaje: 'Credenciales invalidas' });
      expect(error.tipo).toBe('credenciales');
      expect(error.message).toBe('Correo o contraseña incorrectos.');
    });

    it('400: errores por campo del backend', async () => {
      const error = await fallar(400, { errores: { email: ['FORMATO_INVALIDO'] } });
      expect(error.tipo).toBe('validacion');
      expect(error.detalle.errores).toEqual({ email: ['FORMATO_INVALIDO'] });
    });

    it('429: bloqueo temporal con el tiempo de Retry-After', async () => {
      const error = await fallar(429, { mensaje: 'Demasiados intentos' }, { 'Retry-After': '30' });
      expect(error.tipo).toBe('bloqueado');
      expect(error.detalle.reintentarEnSegundos).toBe(30);
    });

    it('503: servicio no disponible, con el correlationId para el soporte', async () => {
      const error = await fallar(503, { mensaje: 'x', correlationId: 'abc-123' });
      expect(error.tipo).toBe('servidor');
      expect(error.detalle.correlationId).toBe('abc-123');
    });

    it('sin respuesta del servidor: error de red', async () => {
      const error = await fallar(0, new ProgressEvent('error'));
      expect(error.tipo).toBe('red');
    });

    // HU-13, CP-LOG-38: el 403 de una cuenta en revisión no es un token CSRF caducado: no se reintenta
    it('403 CUENTA_EN_REVISION: aviso de cuenta en revisión, sin reintentar como si fuera el token CSRF', async () => {
      const error = await fallar(403, { codigo: 'CUENTA_EN_REVISION', mensaje: 'Tu cuenta esta en proceso de revision.' });
      expect(error.tipo).toBe('revision');
      expect(error.message).toContain('revision');
      // http.verify() (afterEach) falla si hubiera una segunda petición de login o de token pendiente
    });

    it('403 sin código (token CSRF caducado) sigue siendo un fallo del servidor tras el reintento', async () => {
      const promesa = servicio.login(USUARIO.email, 'x').catch((error) => error);
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/login`).flush({}, { status: 403, statusText: 'Forbidden' });
      await servirToken('token-2');
      http.expectOne(`${API}/api/auth/login`).flush({}, { status: 403, statusText: 'Forbidden' });
      expect(((await promesa) as ErrorAutenticacion).tipo).toBe('servidor');
    });
  });

  // HU-14 (CP-LOG-67 a CP-LOG-72): tercer factor
  describe('tercer factor', () => {
    it('login: si solo falta el código del correo, devuelve TERCER_FACTOR y no hay sesión', async () => {
      const promesa = servicio.login(USUARIO.email, 'Clave-segura-1'); // CP-LOG-67
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/login`).flush({ requiereTercerFactor: true, mensaje: 'Falta el codigo' });

      expect(await promesa).toBe(TERCER_FACTOR);
      expect(servicio.usuario()).toBeNull();
    });

    it('verificarSegundoFactor: con 3FA devuelve TERCER_FACTOR sin iniciar sesión', async () => {
      const promesa = servicio.verificarSegundoFactor('123456'); // CP-LOG-68
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/2fa/verificar`).flush({ requiereTercerFactor: true, mensaje: 'Falta' });

      expect(await promesa).toBe(TERCER_FACTOR);
      expect(servicio.usuario()).toBeNull();
    });

    it('verificarTercerFactor: envía solo el código con CSRF y guarda al usuario', async () => {
      const promesa = servicio.verificarTercerFactor('048213'); // CP-LOG-69
      await servirToken('token-1');
      const peticion = http.expectOne(`${API}/api/auth/3fa/verificar`);
      expect(peticion.request.method).toBe('POST');
      expect(peticion.request.headers.get('X-CSRF-TOKEN')).toBe('token-1');
      expect(peticion.request.body).toEqual({ codigo: '048213' });
      peticion.flush({ ...USUARIO, mensaje: 'Inicio de sesion correcto' });

      expect(await promesa).toEqual(USUARIO);
      expect(servicio.usuario()).toEqual(USUARIO);
    });

    it('verificarTercerFactor: un código incorrecto es un error de validación por campo', async () => {
      const promesa = servicio.verificarTercerFactor('000000').catch((error) => error); // CP-LOG-70
      await servirToken('token-1');
      http
        .expectOne(`${API}/api/auth/3fa/verificar`)
        .flush({ errores: { codigo: ['CODIGO_INCORRECTO'] } }, { status: 400, statusText: 'Bad Request' });

      const error = await promesa;
      expect(error).toBeInstanceOf(ErrorAutenticacion);
      expect(error.tipo).toBe('validacion');
      expect(error.detalle.errores).toEqual({ codigo: ['CODIGO_INCORRECTO'] });
    });

    it('verificarTercerFactor: un 401 es un desafío caducado o agotado, no unas credenciales incorrectas', async () => {
      const promesa = servicio.verificarTercerFactor('000000').catch((error) => error); // CP-LOG-71
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/3fa/verificar`).flush({}, { status: 401, statusText: 'Unauthorized' });

      expect((await promesa).tipo).toBe('desafio');
    });

    it('reenviarTercerFactor: hace POST con CSRF y sin cuerpo', async () => {
      const promesa = servicio.reenviarTercerFactor(); // CP-LOG-72
      await servirToken('token-1');
      const peticion = http.expectOne(`${API}/api/auth/3fa/reenviar`);
      expect(peticion.request.method).toBe('POST');
      expect(peticion.request.headers.get('X-CSRF-TOKEN')).toBe('token-1');
      peticion.flush(null, { status: 204, statusText: 'No Content' });

      await promesa;
    });
  });

  // HU-14, T14.5 (CP-LOG-73 a CP-LOG-80): configuración forzada de factores
  describe('configuración forzada de factores', () => {
    const BASE = `${API}/api/auth/configuracion-factores`;

    it('verificarSegundoFactor: si además falta configurar algún factor, devuelve CONFIGURAR sin sesión', async () => {
      const promesa = servicio.verificarSegundoFactor('123456'); // CP-LOG-73
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/2fa/verificar`).flush({ configuracionRequerida: true, mensaje: 'Falta' });

      expect(await promesa).toBe(CONFIGURAR);
      expect(servicio.usuario()).toBeNull();
    });

    it('estado, QR y confirmación del 2FA: POST con CSRF y sin datos de la cuenta; devuelve los códigos de recuperación', async () => {
      const estado = servicio.estadoConfiguracion(); // CP-LOG-74
      await servirToken('token-1');
      const peticion = http.expectOne(`${BASE}/estado`);
      expect(peticion.request.method).toBe('POST');
      expect(peticion.request.headers.get('X-CSRF-TOKEN')).toBe('token-1');
      expect(peticion.request.withCredentials).toBe(true);
      peticion.flush({ faltaDosFactores: true, faltaTercerFactor: true });
      expect(await estado).toEqual({ faltaDosFactores: true, faltaTercerFactor: true });

      const qr = servicio.iniciarConfiguracionDosFactores();
      await esperar();
      http.expectOne(`${BASE}/2fa/activacion`).flush({ uri: 'otpauth://x', secreto: 'SECRETO' });
      expect(await qr).toEqual({ uri: 'otpauth://x', secreto: 'SECRETO' });

      const codigos = servicio.confirmarConfiguracionDosFactores('123456');
      await esperar();
      const confirmar = http.expectOne(`${BASE}/2fa/confirmar`);
      expect(confirmar.request.body).toEqual({ codigo: '123456' });
      confirmar.flush({ codigosRecuperacion: ['ABCD-EFGH-IJKL-MNOP'] });
      expect(await codigos).toEqual(['ABCD-EFGH-IJKL-MNOP']);
    });

    it('enviar, reenviar y confirmar el código del correo', async () => {
      const envio = servicio.enviarCodigoConfiguracion(); // CP-LOG-75
      await servirToken('token-1');
      http.expectOne(`${BASE}/3fa/enviar`).flush(null, { status: 204, statusText: 'No Content' });
      await envio;

      const reenvio = servicio.enviarCodigoConfiguracion(true);
      await esperar();
      http.expectOne(`${BASE}/3fa/reenviar`).flush(null, { status: 204, statusText: 'No Content' });
      await reenvio;

      const confirmacion = servicio.confirmarCodigoConfiguracion('654321');
      await esperar();
      const peticion = http.expectOne(`${BASE}/3fa/confirmar`);
      expect(peticion.request.body).toEqual({ codigo: '654321' });
      peticion.flush(null, { status: 204, statusText: 'No Content' });
      await confirmacion;
    });

    it('completar: da la sesión y guarda al usuario', async () => {
      const promesa = servicio.completarConfiguracion(); // CP-LOG-76
      await servirToken('token-1');
      http.expectOne(`${BASE}/completar`).flush({ ...USUARIO, rol: 'ADMIN', mensaje: 'Inicio de sesion correcto' });

      const usuario = await promesa;
      expect(usuario).toEqual({ ...USUARIO, rol: 'ADMIN' });
      expect(servicio.usuario()?.rol).toBe('ADMIN');
    });

    it('completar: si la cuenta ya tenía el código por correo, devuelve TERCER_FACTOR y no hay sesión', async () => {
      const promesa = servicio.completarConfiguracion(); // CP-LOG-77
      await servirToken('token-1');
      http.expectOne(`${BASE}/completar`).flush({ requiereTercerFactor: true, mensaje: 'Falta' });

      expect(await promesa).toBe(TERCER_FACTOR);
      expect(servicio.usuario()).toBeNull();
    });

    it('un 401 es que la configuración caducó (error de desafío), no unas credenciales incorrectas', async () => {
      const promesa = servicio.estadoConfiguracion().catch((error) => error); // CP-LOG-78
      await servirToken('token-1');
      http.expectOne(`${BASE}/estado`).flush({}, { status: 401, statusText: 'Unauthorized' });

      const error = await promesa;
      expect(error).toBeInstanceOf(ErrorAutenticacion);
      expect(error.tipo).toBe('desafio');
    });

    it('un código incorrecto es un error de validación por campo', async () => {
      const promesa = servicio.confirmarCodigoConfiguracion('000000').catch((error) => error); // CP-LOG-79
      await servirToken('token-1');
      http.expectOne(`${BASE}/3fa/confirmar`).flush(
        { errores: { codigo: ['CODIGO_INCORRECTO'] } },
        { status: 400, statusText: 'Bad Request' },
      );

      const error = await promesa;
      expect(error.tipo).toBe('validacion');
      expect(error.detalle.errores).toEqual({ codigo: ['CODIGO_INCORRECTO'] });
    });

    it('completar sin tener todo configurado (409) no deja ninguna sesión', async () => {
      const promesa = servicio.completarConfiguracion().catch((error) => error); // CP-LOG-80
      await servirToken('token-1');
      http.expectOne(`${BASE}/completar`).flush({}, { status: 409, statusText: 'Conflict' });

      expect(await promesa).toBeInstanceOf(ErrorAutenticacion);
      expect(servicio.usuario()).toBeNull();
    });
  });

  describe('verificarSegundoFactor', () => {
    async function fallarCodigo(estado: number, cuerpo: object) {
      const promesa = servicio.verificarSegundoFactor('123456').catch((error) => error);
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/2fa/verificar`).flush(cuerpo, { status: estado, statusText: 'Error' });
      return (await promesa) as ErrorAutenticacion;
    }

    it('400 con código incorrecto: error de validación del campo (se mantiene el paso)', async () => {
      const error = await fallarCodigo(400, { errores: { codigo: ['CODIGO_INCORRECTO'] } });
      expect(error.tipo).toBe('validacion');
      expect(error.detalle.errores).toEqual({ codigo: ['CODIGO_INCORRECTO'] });
    });

    it('401 (intentos agotados o desafío caducado): hay que volver al inicio del login', async () => {
      const error = await fallarCodigo(401, { mensaje: 'La verificacion en dos pasos no es valida o ha caducado' });
      expect(error.tipo).toBe('desafio');
      expect(error.message).toContain('intentos');
      expect(servicio.usuario()).toBeNull();
    });
  });

  describe('restaurarSesion', () => {
    it('con la cookie viva recupera al usuario', async () => {
      const promesa = servicio.restaurarSesion();
      const peticion = http.expectOne(`${API}/api/auth/me`);
      expect(peticion.request.withCredentials).toBe(true);
      peticion.flush(USUARIO);
      await promesa;
      expect(servicio.usuario()).toEqual(USUARIO);
    });

    it('sin sesión (401) deja al usuario en null sin lanzar error', async () => {
      const promesa = servicio.restaurarSesion();
      http.expectOne(`${API}/api/auth/me`).flush({}, { status: 401, statusText: 'Unauthorized' });
      await promesa;
      expect(servicio.usuario()).toBeNull();
    });
  });

  describe('logout', () => {
    it('invalida la sesión y limpia al usuario', async () => {
      await iniciarSesion();
      expect(servicio.usuario()).not.toBeNull();

      const promesa = servicio.logout();
      await servirToken('token-2');
      http.expectOne(`${API}/api/auth/logout`).flush(null, { status: 204, statusText: 'No Content' });
      await promesa;

      expect(servicio.usuario()).toBeNull();
    });

    it('si el servidor falla, limpia igualmente el estado local y avisa del error', async () => {
      await iniciarSesion();

      const resultado = servicio.logout().catch((error) => error);
      await servirToken('token-2');
      http.expectOne(`${API}/api/auth/logout`).flush({}, { status: 503, statusText: 'Unavailable' });

      expect(await resultado).toBeInstanceOf(ErrorAutenticacion);
      expect(servicio.usuario()).toBeNull();
    });
  });

  describe('interceptor', () => {
    it('un 401 en una ruta normal significa sesión caducada: limpia al usuario y va al login', async () => {
      await iniciarSesion();
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

      TestBed.inject(HttpClient)
        .get(`${API}/api/pedidos`)
        .subscribe({ error: () => undefined });
      http.expectOne(`${API}/api/pedidos`).flush({}, { status: 401, statusText: 'Unauthorized' });

      expect(servicio.usuario()).toBeNull();
      expect(navegar).toHaveBeenCalledWith('/login');
    });

    it('un 401 del propio login no se trata como sesión caducada', async () => {
      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

      const promesa = servicio.login(USUARIO.email, 'mala').catch((error) => error);
      await servirToken('token-1');
      http.expectOne(`${API}/api/auth/login`).flush({}, { status: 401, statusText: 'Unauthorized' });
      await promesa;

      expect(navegar).not.toHaveBeenCalled();
    });
  });
});
