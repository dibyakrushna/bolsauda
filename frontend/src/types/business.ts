export interface Business {
  id: string;
  businessName: string;
  businessType: string;
  ownerId: string;
  ownerName: string;
  phoneNumber: string | null;
  email: string | null;
  address: string | null;
  city: string | null;
  state: string | null;
  pincode: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface BusinessFormPayload {
  businessName: string;
  businessType: string;
  phoneNumber?: string;
  email?: string;
  address?: string;
  city?: string;
  state?: string;
  pincode?: string;
}
