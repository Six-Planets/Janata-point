import L from "leaflet";
import { useEffect, useRef } from "react";

export type LatLng = { lat: number; lng: number };
export type Pin = LatLng & { color?: string; label?: string };

// Default view until the user's location is known (Dhaka). Change to your town.
export const DEFAULT_CENTER: LatLng = { lat: 23.8103, lng: 90.4125 };

/** OpenStreetMap via Leaflet. Click to pick a point when `onPick` is given. */
export function MapView({ pins, center, onPick, height = 260 }: { pins: Pin[]; center?: LatLng; onPick?: (p: LatLng) => void; height?: number }) {
  const el = useRef<HTMLDivElement>(null);
  const map = useRef<L.Map | null>(null);
  const layer = useRef<L.LayerGroup | null>(null);
  const pickRef = useRef(onPick);
  pickRef.current = onPick;

  useEffect(() => {
    if (!el.current) return;
    const c = center || pins[0] || DEFAULT_CENTER;
    const m = L.map(el.current).setView([c.lat, c.lng], 15);
    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
      maxZoom: 19,
      attribution: "© OpenStreetMap",
    }).addTo(m);
    layer.current = L.layerGroup().addTo(m);
    m.on("click", (e: L.LeafletMouseEvent) => pickRef.current?.({ lat: e.latlng.lat, lng: e.latlng.lng }));
    map.current = m;
    return () => {
      m.remove();
      map.current = null;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const key = JSON.stringify(pins);
  useEffect(() => {
    const g = layer.current;
    if (!g || !map.current) return;
    g.clearLayers();
    pins.forEach((p) => {
      const mk = L.circleMarker([p.lat, p.lng], { radius: 10, color: "#fff", weight: 3, fillColor: p.color || "#0f766e", fillOpacity: 1 });
      if (p.label) mk.bindTooltip(p.label, { permanent: true, direction: "top", offset: [0, -10] });
      mk.addTo(g);
    });
    if (pins.length > 1) map.current.fitBounds(L.latLngBounds(pins.map((p) => [p.lat, p.lng])), { padding: [40, 40], maxZoom: 16 });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);

  useEffect(() => {
    if (center && map.current) map.current.setView([center.lat, center.lng], map.current.getZoom());
  }, [center?.lat, center?.lng]);

  return <div ref={el} className="map" style={{ height }} />;
}

/** Ask the browser for the current position (needs https or localhost). */
export function currentPosition(): Promise<LatLng> {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) return reject(new Error("Location is not available on this device"));
    navigator.geolocation.getCurrentPosition(
      (p) => resolve({ lat: p.coords.latitude, lng: p.coords.longitude }),
      (e) => reject(new Error(e.message)),
      { enableHighAccuracy: true, timeout: 10000 }
    );
  });
}
