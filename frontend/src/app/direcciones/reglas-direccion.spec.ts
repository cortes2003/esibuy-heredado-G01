import { FormControl } from '@angular/forms';

import { CampoDireccion, codigoError, mensajeCampo, validadoresDe } from './reglas-direccion';

/**
 * HU-15 T15.3 (CP-DIR-19 a CP-DIR-25). Las reglas del navegador replican las de ValidadorDireccion del backend
 * (CP-DIR-01 a CP-DIR-18): calle y ciudad no pueden ser solo números, el número solo admite cifras y cada campo
 * limita caracteres y longitud. El servidor vuelve a validar siempre.
 */
describe('CP-DIR reglas de la dirección en el navegador', () => {
  it('CP-DIR-19 acepta una dirección válida', () => {
    const validos: [CampoDireccion, string][] = [
      ['destinatario', "María-José O'Neil Jr."],
      ['calle', 'Calle 2 de Mayo'],
      ['calle', 'Plaza 1º de Mayo'],
      ['numero', '223'],
      ['pisoPuerta', '2ºB'],
      ['pisoPuerta', ''],
      ['codigoPostal', '13001'],
      ['ciudad', 'Ciudad Real'],
      ['provincia', 'Ávila'],
    ];
    for (const [campo, valor] of validos) {
      expect(codigoError(campo, valor), `${campo}=${valor}`).toBeNull();
    }
  });

  it('CP-DIR-20 calle o ciudad formadas solo por números se rechazan', () => {
    for (const valor of ['223', '0', '12 34']) {
      expect(codigoError('calle', valor)).toBe('SIN_LETRAS');
    }
    for (const valor of ['232333', '28 001']) {
      expect(codigoError('ciudad', valor)).toBe('SIN_LETRAS');
    }
  });

  it('CP-DIR-21 texto formado solo por símbolos se rechaza', () => {
    for (const valor of ['---', '...', "'", ',,,', 'º']) {
      expect(codigoError('calle', valor), valor).toBe('SIN_LETRAS');
      expect(codigoError('ciudad', valor), valor).toBe('SIN_LETRAS');
    }
  });

  it('CP-DIR-22 el número solo admite cifras (máximo 5)', () => {
    for (const valor of ['mm', '12B', 's/n', '1 2', '-1', '1.5', '<script>']) {
      expect(codigoError('numero', valor), valor).toBe('SOLO_NUMEROS');
    }
    expect(codigoError('numero', '')).toBe('OBLIGATORIO');
    expect(codigoError('numero', '123456')).toBe('LONGITUD_EXCESIVA');
    expect(codigoError('numero', '12345')).toBeNull();
  });

  it('CP-DIR-23 caracteres peligrosos y longitudes excesivas se rechazan', () => {
    expect(codigoError('calle', '<script>alert(1)</script>')).toBe('FORMATO_INVALIDO');
    expect(codigoError('calle', 'Calle {x}')).toBe('FORMATO_INVALIDO');
    expect(codigoError('ciudad', 'Madrid 2')).toBe('FORMATO_INVALIDO');
    expect(codigoError('destinatario', 'Ana 2')).toBe('FORMATO_INVALIDO');
    expect(codigoError('pisoPuerta', '<b>')).toBe('FORMATO_INVALIDO');
    expect(codigoError('pisoPuerta', 'A'.repeat(31))).toBe('LONGITUD_EXCESIVA');
    expect(codigoError('calle', 'C'.repeat(101))).toBe('LONGITUD_EXCESIVA');
    expect(codigoError('ciudad', 'M'.repeat(81))).toBe('LONGITUD_EXCESIVA');
    expect(codigoError('destinatario', 'A'.repeat(101))).toBe('LONGITUD_EXCESIVA');
    expect(codigoError('calle', 'C'.repeat(100))).toBeNull();
  });

  it('CP-DIR-24 los obligatorios vacíos o en blanco se rechazan y el código postal exige formato español', () => {
    for (const campo of ['destinatario', 'calle', 'numero', 'ciudad', 'provincia', 'codigoPostal'] as const) {
      expect(codigoError(campo, ''), campo).toBe('OBLIGATORIO');
      expect(codigoError(campo, '   '), campo).toBe('OBLIGATORIO');
    }
    expect(codigoError('codigoPostal', '99999')).toBe('FORMATO_INVALIDO');
    expect(codigoError('codigoPostal', '1300')).toBe('FORMATO_INVALIDO');
  });

  it('CP-DIR-25 el validador de Angular y el mensaje junto al campo salen del mismo código', () => {
    const control = new FormControl('223', { validators: validadoresDe('calle'), nonNullable: true });
    expect(control.invalid).toBe(true);
    expect(mensajeCampo('calle', control.errors)).toBe('La calle no puede ser solo números: añade el nombre de la vía.');
    control.setValue('Calle Mayor');
    expect(control.valid).toBe(true);
    expect(mensajeCampo('calle', control.errors)).toBeNull();

    const numero = new FormControl('mm', { validators: validadoresDe('numero'), nonNullable: true });
    expect(mensajeCampo('numero', numero.errors)).toBe('El número solo puede contener cifras (hasta 5).');
  });

  it('CP-DIR-25b un código del servidor se traduce al mismo mensaje y uno desconocido a uno genérico', () => {
    expect(mensajeCampo('ciudad', { SIN_LETRAS: true })).toBe('La ciudad no puede ser solo números ni símbolos.');
    expect(mensajeCampo('ciudad', { CODIGO_NUEVO: true })).toBe('Revisa este campo.');
  });
});
