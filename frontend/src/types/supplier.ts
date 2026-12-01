export interface Supplier {
  id: string;
  supplierName: string;
  businessId: string;
  businessName: string;
  contactPerson: string | null;
  phoneNumber: string;
  alternatePhone: string | null;
  email: string | null;
  address: string | null;
  city: string | null;
  state: string | null;
  notes: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface SupplierFormPayload {
  supplierName: string;
  contactPerson?: string;
  phoneNumber: string;
  alternatePhone?: string;
  email?: string;
  address?: string;
  city?: string;
  state?: string;
  notes?: string;
}

export interface SupplierCreatePayload extends SupplierFormPayload {
  businessId: string;
}
