import HomePage from './pages/HomePage';
import VerifyPage from './pages/VerifyPage';
import AdminPage from './pages/AdminPage';

/** Three pages, so a tiny path switch is enough (no router dependency). */
export default function App() {
  const path = window.location.pathname;
  const verify = path.match(/^\/verify\/([^/]+)\/?$/);
  const isAdmin = path.startsWith('/admin');

  let page = <HomePage />;
  if (verify) page = <div className="narrow page-pad"><VerifyPage receiptNo={decodeURIComponent(verify[1])} /></div>;
  else if (isAdmin) page = <div className="container page-pad"><AdminPage /></div>;

  return (
    <>
      <header className="topbar">
        <a href="/" className="brand">
          <span className="brand-mark">P</span>
          <span className="brand-name">PROSPERR.IO</span>
          <span className="brand-sub">Rent Receipts</span>
        </a>
        <nav className="nav">
          {isAdmin
            ? <a className="chip" href="/">Back to app</a>
            : <a className="chip" href="https://www.prosperr.io/create-rent-agreement-online/bengaluru" target="_blank" rel="noreferrer">Need a rental agreement?</a>}
        </nav>
      </header>
      {page}
      <footer className="footer">
        <div className="container row">
          <span>
            Receipts are generated from the details you enter. They are valid only when signed by your landlord or
            backed by a payment reference. HRA exemption applies only under the old tax regime.
          </span>
        </div>
      </footer>
    </>
  );
}
