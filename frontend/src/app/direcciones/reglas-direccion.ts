import { ValidationErrors, ValidatorFn } from '@angular/forms';

/**
 * Reglas de los campos de una dirección (HU-15). Replican las de ValidadorDireccion del backend (mismos códigos de
 * error: OBLIGATORIO, SIN_LETRAS, SOLO_NUMEROS, FORMATO_INVALIDO, LONGITUD_EXCESIVA), así que el mismo mensaje sirve
 * para un error del navegador y para uno que devuelva el servidor. El servidor siempre vuelve a validar.
 */
export type CampoDireccion =
  | 'destinatario'
  | 'calle'
  | 'numero'
  | 'pisoPuerta'
  | 'codigoPostal'
  | 'ciudad'
  | 'provincia';

const LONGITUD: Record<CampoDireccion, number> = {
  destinatario: 100,
  calle: 100,
  numero: 5,
  pisoPuerta: 30,
  codigoPostal: 5,
  ciudad: 80,
  provincia: 80,
};

/** Calle: letras, cifras, espacios y . , ' ’ - / º ª. Con al menos una letra (º y ª no cuentan). */
const CARACTERES_CALLE = /^[\p{L}\d .,'’ºª/-]+$/u;
/** Ciudad, provincia y destinatario: letras, espacios y . , ' ’ - (sin cifras). */
const CARACTERES_NOMBRE = /^[\p{L} .,'’-]+$/u;
const CARACTERES_PISO_PUERTA = /^[\p{L}\d .,/ºª-]+$/u;
const SOLO_CIFRAS = /^\d+$/;
const CODIGO_POSTAL = /^(0[1-9]|[1-4]\d|5[0-2])\d{3}$/;

function tieneLetra(texto: string): boolean {
  return /\p{L}/u.test(texto.replace(/[ºª]/g, ''));
}

function validarTexto(campo: CampoDireccion, texto: string, permitidos: RegExp): string | null {
  if (texto.length > LONGITUD[campo]) {
    return 'LONGITUD_EXCESIVA';
  }
  if (!tieneLetra(texto)) {
    return 'SIN_LETRAS';
  }
  return permitidos.test(texto) ? null : 'FORMATO_INVALIDO';
}

/** Opcional: vacío vale. */
function validarPisoPuerta(texto: string): string | null {
  if (texto === '') {
    return null;
  }
  if (texto.length > LONGITUD.pisoPuerta) {
    return 'LONGITUD_EXCESIVA';
  }
  return CARACTERES_PISO_PUERTA.test(texto) ? null : 'FORMATO_INVALIDO';
}

function validarNumero(texto: string): string | null {
  if (!SOLO_CIFRAS.test(texto)) {
    return 'SOLO_NUMEROS';
  }
  return texto.length > LONGITUD.numero ? 'LONGITUD_EXCESIVA' : null;
}

/** Código de error del campo (el mismo que devolvería el servidor), o null si el valor es válido. */
export function codigoError(campo: CampoDireccion, valor: string | null | undefined): string | null {
  const texto = (valor ?? '').trim();
  if (campo === 'pisoPuerta') {
    return validarPisoPuerta(texto);
  }
  if (texto === '') {
    return 'OBLIGATORIO';
  }
  switch (campo) {
    case 'calle':
      return validarTexto(campo, texto, CARACTERES_CALLE);
    case 'destinatario':
    case 'ciudad':
    case 'provincia':
      return validarTexto(campo, texto, CARACTERES_NOMBRE);
    case 'numero':
      return validarNumero(texto);
    case 'codigoPostal':
      return CODIGO_POSTAL.test(texto) ? null : 'FORMATO_INVALIDO';
  }
}

/** Validador de Angular de un campo: el error se llama como el código ({ SIN_LETRAS: true }). */
export function validadoresDe(campo: CampoDireccion): ValidatorFn[] {
  return [
    (control) => {
      const codigo = codigoError(campo, control.value as string | null);
      return codigo ? { [codigo]: true } : null;
    },
  ];
}

const MENSAJES: Record<CampoDireccion, Record<string, string>> = {
  destinatario: {
    OBLIGATORIO: 'Indica el destinatario.',
    SIN_LETRAS: 'El destinatario debe llevar letras.',
    FORMATO_INVALIDO: 'El destinatario solo puede llevar letras, espacios y los signos . , \' - (sin números).',
    LONGITUD_EXCESIVA: 'El destinatario admite como máximo 100 caracteres.',
  },
  calle: {
    OBLIGATORIO: 'Indica la calle.',
    SIN_LETRAS: 'La calle no puede ser solo números: añade el nombre de la vía.',
    FORMATO_INVALIDO: 'La calle solo puede llevar letras, números, espacios y los signos . , \' - / º ª.',
    LONGITUD_EXCESIVA: 'La calle admite como máximo 100 caracteres.',
  },
  numero: {
    OBLIGATORIO: 'Indica el número.',
    SOLO_NUMEROS: 'El número solo puede contener cifras (hasta 5).',
    LONGITUD_EXCESIVA: 'El número admite como máximo 5 cifras.',
  },
  pisoPuerta: {
    FORMATO_INVALIDO: 'Piso y puerta solo pueden llevar letras, números, espacios y los signos . , / - º ª.',
    LONGITUD_EXCESIVA: 'Piso y puerta admiten como máximo 30 caracteres.',
  },
  codigoPostal: {
    OBLIGATORIO: 'Indica el código postal.',
    FORMATO_INVALIDO: 'Código postal español de 5 cifras (01000-52999).',
  },
  ciudad: {
    OBLIGATORIO: 'Indica la ciudad.',
    SIN_LETRAS: 'La ciudad no puede ser solo números ni símbolos.',
    FORMATO_INVALIDO: 'La ciudad solo puede llevar letras, espacios y los signos . , \' - (sin números).',
    LONGITUD_EXCESIVA: 'La ciudad admite como máximo 80 caracteres.',
  },
  provincia: {
    OBLIGATORIO: 'Indica la provincia.',
    SIN_LETRAS: 'La provincia no puede ser solo números ni símbolos.',
    FORMATO_INVALIDO: 'La provincia solo puede llevar letras, espacios y los signos . , \' - (sin números).',
    LONGITUD_EXCESIVA: 'La provincia admite como máximo 80 caracteres.',
  },
};

/** Mensaje junto al campo para los errores de un control (o para un código del servidor como { SIN_LETRAS: true }). */
export function mensajeCampo(campo: CampoDireccion, errores: ValidationErrors | null): string | null {
  if (!errores) {
    return null;
  }
  const codigo = Object.keys(errores)[0];
  return MENSAJES[campo][codigo] ?? 'Revisa este campo.';
}
