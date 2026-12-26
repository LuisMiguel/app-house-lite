module.exports = function registerHelpers(Handlebars) {
  Handlebars.registerHelper('safeName', function (name) {
    const value = typeof name === 'string' ? name : '';
    return value === 'delete' ? 'deleteOperation' : value;
  });
};
