const EmptyState = ({ icon: Icon, title, children, action }) => (
  <div className="flex flex-col items-center text-center px-6 py-16 sm:py-20 border border-dashed border-zinc-300 rounded-xl">
    {Icon && <Icon className="w-10 h-10 text-zinc-400 mb-4" strokeWidth={1.5} />}
    <h2 className="text-lg font-semibold text-zinc-900">{title}</h2>
    {children && <p className="mt-1.5 text-sm text-zinc-500 max-w-sm">{children}</p>}
    {action && <div className="mt-6">{action}</div>}
  </div>
);

export default EmptyState;
