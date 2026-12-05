import { describe, expect, it } from 'vitest'
import { mascaraCpf, mascaraTelefone, telefoneTexto } from './formatacao'

describe('máscaras', () => {
  it('telefone vai se formando enquanto digita', () => {
    expect(['2', '21', '219', '219876', '2198765432', '21987654321', '219876543210'].map(mascaraTelefone)).toEqual([
      '(2', '(21', '(21) 9', '(21) 9876', '(21) 9876-5432', '(21) 98765-4321', '(21) 98765-4321',
    ])
  })
  it('cpf vai se formando enquanto digita', () => {
    expect(['123', '1234', '1234567', '1234567890', '12345678901'].map(mascaraCpf)).toEqual([
      '123', '123.4', '123.456.7', '123.456.789-0', '123.456.789-01',
    ])
  })
  it('telefone para exibir', () => {
    expect(telefoneTexto('21987654321')).toBe('(21) 98765-4321')
    expect(telefoneTexto('2133334444')).toBe('(21) 3333-4444')
    expect(telefoneTexto('123')).toBe('123')
    expect(telefoneTexto(null)).toBe('')
  })
})
