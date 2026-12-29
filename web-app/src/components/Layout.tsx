import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { Navbar } from './Navbar';

export function Layout({ children }: { children: ReactNode }) {
  const { isAuthenticated } = useAuth();

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />
      <main className="flex-1">{children}</main>
      <footer className="border-t border-slate-200/80 bg-white">
        <div className="mx-auto flex max-w-6xl flex-col items-center justify-between gap-3 px-4 py-6 text-xs text-slate-500 sm:flex-row sm:px-6">
          <p>Platform Foundation &middot; Java 25, Spring Boot 4 &amp; React TypeScript</p>
          <div className="flex items-center gap-5">
            <Link to="/" className="hover:text-slate-800">
              Home
            </Link>
            <Link to="/about" className="hover:text-slate-800">
              About
            </Link>
            {isAuthenticated && (
              <Link to="/profile" className="hover:text-slate-800">
                Profile
              </Link>
            )}
          </div>
        </div>
      </footer>
    </div>
  );
}
