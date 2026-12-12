import React from "react";
import ReactDOM from "react-dom/client";
import { BrowserRouter, HashRouter } from "react-router-dom";
import { IS_APP } from "./api";
import "leaflet/dist/leaflet.css";
import "./styles.css";
import "./chat.css";
import { App } from "./App";
import { AuthProvider } from "./auth";
import { I18nProvider } from "./i18n";

// The Android app loads index.html from local files, so it uses #/hash routes.
const Router = IS_APP ? HashRouter : BrowserRouter;

ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <Router>
      <I18nProvider>
        <AuthProvider>
          <App />
        </AuthProvider>
      </I18nProvider>
    </Router>
  </React.StrictMode>
);
