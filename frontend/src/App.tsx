import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { ProtectedRoute } from "./components/ProtectedRoute";
import { AppLayout } from "./components/layout/AppLayout";
import { AuthProvider } from "./context/AuthContext";
import { BusinessProvider } from "./context/BusinessContext";
import { BusinessesPage } from "./pages/BusinessesPage";
import { ComparisonPage } from "./pages/ComparisonPage";
import { HomePage } from "./pages/HomePage";
import { LoginPage } from "./pages/LoginPage";
import { ProductsPage } from "./pages/ProductsPage";
import { PurchasesPage } from "./pages/PurchasesPage";
import { QuotationsPage } from "./pages/QuotationsPage";
import { RegisterPage } from "./pages/RegisterPage";
import { SuppliersPage } from "./pages/SuppliersPage";
import { VoiceQuotationPage } from "./pages/VoiceQuotationPage";

export function App() {
  return (
    <AuthProvider>
      <BusinessProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route element={<ProtectedRoute />}>
              <Route element={<AppLayout title="BolSauda" />}>
                <Route path="/" element={<HomePage />} />
                <Route path="/businesses" element={<BusinessesPage />} />
                <Route path="/suppliers" element={<SuppliersPage />} />
                <Route path="/products" element={<ProductsPage />} />
                <Route path="/quotations" element={<QuotationsPage />} />
                <Route path="/quotations/voice" element={<VoiceQuotationPage />} />
                <Route path="/comparisons" element={<ComparisonPage />} />
                <Route path="/purchases" element={<PurchasesPage />} />
              </Route>
            </Route>
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </BrowserRouter>
      </BusinessProvider>
    </AuthProvider>
  );
}

export default App;
