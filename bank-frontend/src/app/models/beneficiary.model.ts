/** Mirrors `org.sid.commonapi.enums.PersonType`. */
export type PersonType = 'PHYSIQUE' | 'MORALE';

export const PERSON_TYPES: readonly PersonType[] = ['PHYSIQUE', 'MORALE'];

/** Mirrors `BeneficiaryResponse` (read model). */
export interface Beneficiary {
  id: string;
  firstName: string;
  lastName: string;
  rib: string;
  type: PersonType;
}

/** Body of POST / PUT `/api/commands/beneficiaries`. */
export interface BeneficiaryRequest {
  firstName: string;
  lastName: string;
  rib: string;
  type: PersonType;
}
